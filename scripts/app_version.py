#!/usr/bin/env python3
"""Metadata-only release automation and local store builds. Python standard library only."""

import argparse
import json
import os
from pathlib import Path
import plistlib
import re
import shutil
import subprocess
import sys


ROOT = Path(__file__).resolve().parents[1]
PROPERTIES = "gradle.properties"
XCCONFIG = "iosApp/Configuration/Config.xcconfig"
PROJECT = "iosApp/iosApp.xcodeproj/project.pbxproj"
CONFIG = json.loads((ROOT / "scripts/versioning.json").read_text())
TITLE = re.compile(
    r"(?P<type>feat|fix|chore|docs|style|refactor|perf|test|build|ci|revert)"
    r"(?:\([a-z0-9][a-z0-9._/-]*\))?(?P<breaking>!)?: (?P<description>\S[^\r\n]*)"
)
VERSION = re.compile(r"(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)")
BUILD_PREFIX = "store-build/"
MAX_BUILD = 2_100_000_000


def run(args, **kwargs):
    return subprocess.run(
        [str(arg) for arg in args], cwd=ROOT, check=True, text=True, **kwargs
    )


def git(*args):
    return run(["git", *args], capture_output=True).stdout.strip()


def committed_file(sha, path):
    return run(["git", "show", f"{sha}:{path}"], capture_output=True).stdout


def title_bump(title):
    match = TITLE.fullmatch(title)
    if not match:
        raise ValueError(
            f"Invalid PR title: {title!r}. Use 'feat: description', "
            "'fix(scope): description', or another supported Conventional Commit type. "
            "Edit this PR's title; do not recreate the PR or rename the branch."
        )
    if match["breaking"]:
        return 3
    return {"feat": 2, "fix": 1}.get(match["type"], 0)


def version_tuple(value):
    match = VERSION.fullmatch(value)
    if not match:
        raise ValueError(f"Invalid app version: {value!r}; expected MAJOR.MINOR.PATCH")
    return tuple(int(part) for part in match.groups())


def next_version(version, bump):
    major, minor, patch = version_tuple(version)
    if bump == 3:
        return f"{major + 1}.0.0"
    if bump == 2:
        return f"{major}.{minor + 1}.0"
    if bump == 1:
        return f"{major}.{minor}.{patch + 1}"
    return version


def build_number(value):
    if not re.fullmatch(r"[1-9][0-9]*", str(value)):
        raise ValueError("Build number must be a positive integer without leading zeroes")
    number = int(value)
    if number > MAX_BUILD:
        raise ValueError(f"Build number exceeds Android's limit ({MAX_BUILD})")
    return number


def setting(text, key):
    values = re.findall(rf"^{re.escape(key)}[ \t]*=[ \t]*([^\r\n]+?)[ \t]*\r?$", text, re.MULTILINE)
    if len(values) != 1:
        raise ValueError(f"Expected exactly one {key} setting, found {len(values)}")
    return values[0]


def replace_setting(text, key, value):
    setting(text, key)
    return re.sub(
        rf"^({re.escape(key)}[ \t]*=[ \t]*)[^\r\n]+", rf"\g<1>{value}", text, flags=re.MULTILINE
    )


def version_files(read):
    props, ios, project = (read(path) for path in (PROPERTIES, XCCONFIG, PROJECT))
    name = setting(props, "APP_VERSION_NAME")
    code = build_number(setting(props, "APP_VERSION_CODE"))
    version_tuple(name)
    # Target-level overrides silently beat the shared xcconfig.
    if re.search(r"\b(?:MARKETING_VERSION|CURRENT_PROJECT_VERSION)\s*=", project):
        raise ValueError("Remove version overrides from project.pbxproj; inherit Config.xcconfig")
    return props, ios, name, code


def check_sync(read):
    props, ios, name, code = version_files(read)
    if setting(ios, "MARKETING_VERSION") != name or setting(ios, "CURRENT_PROJECT_VERSION") != str(code):
        raise ValueError("Version mismatch. Run ./scripts/sync-version.sh")
    return name, code


def read_local(path):
    return (ROOT / path).read_text()


def sync(check=False):
    if check:
        name, code = check_sync(read_local)
    else:
        props, ios, name, code = version_files(read_local)
        updated = replace_setting(ios, "MARKETING_VERSION", name)
        updated = replace_setting(updated, "CURRENT_PROJECT_VERSION", code)
        if updated != ios:
            (ROOT / XCCONFIG).write_text(updated)
    print(f"App version: {name}; default development build: {code}")


class GitHubError(RuntimeError):
    def __init__(self, status, message):
        self.status = status
        super().__init__(message)


class GitHub:
    def __init__(self, repository=None):
        self.repository = repository or CONFIG["repository"]
        if not re.fullmatch(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+", self.repository):
            raise ValueError("Expected GitHub repository OWNER/REPO")
        environment = os.environ.get("GH_REPO") or os.environ.get("GITHUB_REPOSITORY")
        origin = git("remote", "get-url", "origin")
        match = re.fullmatch(
            r"(?:git@github\.com:|https://github\.com/|ssh://git@github\.com/)"
            r"([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+?)(?:\.git)?/?", origin,
        )
        if not match or match[1].lower() != self.repository.lower():
            raise ValueError("Git origin must match the repository in scripts/versioning.json")
        if environment and environment.lower() != self.repository.lower():
            raise ValueError("GitHub environment targets a different repository; refusing publication/allocation")

    def api(self, path, data=None, method=None, paginate=False):
        args = ["gh", "api", f"repos/{self.repository}/{path}", "--method", method or ("POST" if data is not None else "GET")]
        if paginate:
            args += ["--paginate", "--slurp"]
        if data is not None:
            args += ["--input", "-"]
        result = subprocess.run(
            args, cwd=ROOT, text=True, capture_output=True,
            input=json.dumps(data) if data is not None else None,
        )
        if result.returncode:
            status = re.search(r"HTTP (\d+)", result.stderr)
            raise GitHubError(int(status[1]) if status else 0, result.stderr.strip())
        return json.loads(result.stdout) if result.stdout.strip() else None

    def optional(self, path):
        try:
            return self.api(path)
        except GitHubError as error:
            if error.status == 404:
                return None
            raise

    def pages(self, path):
        return [item for page in self.api(path, paginate=True) for item in page]

    def ensure_tag(self, tag, sha):
        existing = self.optional(f"git/ref/tags/{tag}")
        if existing:
            obj = existing["object"]
            while obj["type"] == "tag":
                obj = self.api(f"git/tags/{obj['sha']}")["object"]
            if obj["sha"] != sha or obj["type"] != "commit":
                raise ValueError(f"Tag {tag} already points elsewhere; it will not be overwritten")
            return
        self.api("git/refs", {"ref": f"refs/tags/{tag}", "sha": sha})

    def ensure_release(self, version, sha, previous):
        tag = f"v{version}"
        self.ensure_tag(tag, sha)
        existing = self.optional(f"releases/tags/{tag}")
        if existing:
            if existing["draft"] or existing["prerelease"]:
                raise ValueError(f"Existing {tag} release is draft/prerelease; review it manually")
            print(f"Release already published: {existing['html_url']}")
            return
        notes = self.api("releases/generate-notes", {
            "tag_name": tag, "previous_tag_name": f"v{previous}", "target_commitish": sha,
        })
        published = self.api("releases", {
            "tag_name": tag, "target_commitish": sha, "name": tag,
            "body": notes["body"] + "\n\nSource release only. Build apps locally; upload to stores manually.\n",
            "draft": False, "prerelease": False,
        })
        print(f"Published: {published['html_url']}")


def ancestor(base, head):
    result = subprocess.run(["git", "merge-base", "--is-ancestor", base, head], cwd=ROOT)
    if result.returncode not in (0, 1):
        raise ValueError("Unable to verify release ancestry; fetch full history")
    return result.returncode == 0


def release_marker(sha):
    message = git("show", "-s", "--format=%B", sha)
    match = re.fullmatch(
        r"chore\(release\): v([0-9]+\.[0-9]+\.[0-9]+)\n\nApp-Version-Release: v\1", message
    )
    return match[1] if match else None


def commit_version(sha):
    return check_sync(lambda path: committed_file(sha, path))[0]


def release_context(head):
    baseline, version = CONFIG["baseline_commit"], CONFIG["baseline_version"]
    if not ancestor(baseline, head):
        raise ValueError("Configured release baseline is not an ancestor of the release branch")
    tags = []
    for tag in git("tag", "--list", "v*").splitlines():
        if VERSION.fullmatch(tag[1:]):
            sha = git("rev-parse", f"{tag}^{{commit}}")
            if ancestor(sha, head) and version_tuple(tag[1:]) > version_tuple(version):
                tags.append((version_tuple(tag[1:]), tag[1:], sha))
    tags.sort()
    for _, current, sha in tags:
        if not ancestor(baseline, sha) or release_marker(sha) != current or commit_version(sha) != current:
            raise ValueError(f"Unrecognized or divergent release tag v{current}; review before proceeding")
        baseline, version = sha, current
    previous = tags[-2][1] if len(tags) > 1 else CONFIG["baseline_version"]
    return baseline, version, previous


def merged_title(github, sha):
    prs = github.pages(f"commits/{sha}/pulls?per_page=100")
    matches = [pr for pr in prs if pr["merged_at"] and pr["base"]["ref"] == CONFIG["release_branch"] and pr["merge_commit_sha"] == sha]
    if len(matches) != 1:
        raise ValueError(f"Commit {sha} is not exactly one merged release-branch PR. Direct pushes are not releasable.")
    return matches[0]["title"]


def publish_release(github):
    branch = CONFIG["release_branch"]
    # An API compare-and-swap style fast-forward update prevents overwriting a PR
    # that merges while the version commit is being prepared. Retry from new head.
    for attempt in range(5):
        run(["git", "fetch", "origin", branch, "--tags"], capture_output=True)
        head = git("rev-parse", "FETCH_HEAD")
        base, current, previous = release_context(head)
        if current != CONFIG["baseline_version"]:
            github.ensure_release(current, base, previous)  # Recover a failed publication.
        commits = git("rev-list", "--first-parent", "--reverse", f"{base}..{head}").splitlines()
        bump = 0
        recovered = False
        for sha in commits:
            pending = release_marker(sha)
            if pending:
                if not bump or pending != next_version(current, bump) or commit_version(sha) != pending:
                    raise ValueError(f"Inconsistent pending release commit {sha}")
                github.ensure_tag(f"v{CONFIG['baseline_version']}", CONFIG["baseline_commit"])
                github.ensure_release(pending, sha, current)
                recovered = True
                break
            bump = max(bump, title_bump(merged_title(github, sha)))
        if recovered:
            continue  # Refetch recovered tag before considering later PRs.
        if not bump:
            print("No releasable changes; no version bump or release needed.")
            return
        name = next_version(current, bump)
        def read(path):
            return committed_file(head, path)

        props, ios, tracked_name, _ = version_files(read)
        check_sync(read)
        if tracked_name != current:
            raise ValueError("Tracked app version differs from release history; review the baseline/manual edits")
        files = {
            PROPERTIES: replace_setting(props, "APP_VERSION_NAME", name),
            XCCONFIG: replace_setting(ios, "MARKETING_VERSION", name),
        }
        parent = github.api(f"git/commits/{head}")
        tree = github.api("git/trees", {
            "base_tree": parent["tree"]["sha"],
            "tree": [{"path": path, "mode": "100644", "type": "blob", "content": content} for path, content in files.items()],
        })
        commit = github.api("git/commits", {
            "message": f"chore(release): v{name}\n\nApp-Version-Release: v{name}",
            "tree": tree["sha"], "parents": [head],
        })
        try:
            github.api(f"git/refs/heads/{branch}", {"sha": commit["sha"], "force": False}, method="PATCH")
        except GitHubError as error:
            latest = github.api(f"git/ref/heads/{branch}")["object"]["sha"]
            if error.status in (409, 422) and latest != head:
                continue
            raise
        github.ensure_tag(f"v{CONFIG['baseline_version']}", CONFIG["baseline_commit"])
        github.ensure_release(name, commit["sha"], current)
        return
    raise ValueError("Release branch kept changing or publication recovery needs another run; rerun the workflow")


def reserve_build(github, sha, name, platform, default_code):
    configured = github.optional("actions/variables/STORE_BUILD_NUMBER_FLOOR")
    if not configured:
        raise ValueError(
            "Store builds are disabled until STORE_BUILD_NUMBER_FLOOR is set as a GitHub repository variable. "
            "Confirm the highest build number already uploaded to BOTH stores first."
        )
    floor = build_number(configured["value"])
    if floor < default_code:
        raise ValueError("STORE_BUILD_NUMBER_FLOOR must be at least the tracked development build number")
    for attempt in range(10):
        refs = github.pages(f"git/matching-refs/tags/{BUILD_PREFIX}?per_page=100")
        codes = [floor]
        for ref in refs:
            suffix = ref["ref"].removeprefix(f"refs/tags/{BUILD_PREFIX}")
            codes.append(build_number(suffix))
        code = build_number(max(codes) + 1)
        obj = github.api("git/tags", {
            "tag": f"{BUILD_PREFIX}{code}", "object": sha, "type": "commit",
            "message": f"Store build {code}\nVersion: {name}\nPlatform: {platform}\nSource: {sha}\n",
        })
        try:
            # GitHub creates refs atomically. Concurrent clients cannot reserve
            # the same number, even on different computers. Never delete these tags.
            github.api("git/refs", {"ref": f"refs/tags/{BUILD_PREFIX}{code}", "sha": obj["sha"]})
            return code
        except GitHubError as error:
            if error.status == 422 and github.optional(f"git/ref/tags/{BUILD_PREFIX}{code}"):
                continue
            raise
    raise ValueError("Build-number contention; retry. No existing number will be reused.")


def android_tool():
    installed = shutil.which("bundletool")
    if installed:
        return [installed]
    jar = os.environ.get("BUNDLETOOL_JAR")
    if jar and Path(jar).is_file() and shutil.which("java"):
        return ["java", "-jar", str(Path(jar).resolve())]
    raise ValueError("Install bundletool (or set BUNDLETOOL_JAR and install Java) to verify the final AAB")


def artifact_version(artifact, platform, tool=None):
    if platform == "ios":
        apps = list((artifact / "Products/Applications").glob("*.app"))
        if len(apps) != 1:
            raise ValueError("Expected exactly one application in the Xcode archive")
        with (apps[0] / "Info.plist").open("rb") as stream:
            info = plistlib.load(stream)
        return info["CFBundleShortVersionString"], str(info["CFBundleVersion"])
    values = []
    for attribute in ("versionName", "versionCode"):
        value = run(
            [*tool, "dump", "manifest", f"--bundle={artifact}", f"--xpath=/manifest/@android:{attribute}"],
            capture_output=True,
        ).stdout.strip()
        values.append(value)
    return tuple(values)


def store_build(github, platform, tag=None):
    name, default_code = check_sync(read_local)
    if git("status", "--porcelain"):
        raise ValueError("Store builds require a clean, committed source tree. Preserve your work and use a release worktree.")
    tag = tag or f"v{name}"
    if tag != f"v{name}":
        raise ValueError("Requested tag must match this checkout's app version")
    sha = git("rev-parse", "HEAD")
    published = github.api(f"releases/tags/{tag}")
    if published["draft"] or published["prerelease"]:
        raise ValueError("Select a published, non-prerelease GitHub release")
    ref = github.api(f"git/ref/tags/{tag}")["object"]
    while ref["type"] == "tag":
        ref = github.api(f"git/tags/{ref['sha']}")["object"]
    if ref["type"] != "commit" or ref["sha"] != sha:
        raise ValueError(f"HEAD must exactly match {tag}. Create a separate worktree at the release tag.")
    if platform == "android":
        tool = android_tool()  # Preflight BEFORE consuming a number.
    else:
        tool = None
        if not shutil.which("xcodebuild"):
            raise ValueError("iOS archive creation requires Xcode on macOS")
    code = reserve_build(github, sha, name, platform, default_code)
    output = ROOT / ".app-build" / str(code)
    output.mkdir(parents=True, exist_ok=False)
    receipt = {"repository": github.repository, "tag": tag, "commit": sha, "version": name, "build": code, "platform": platform, "status": "reserved"}
    receipt_path = output / "build.json"
    receipt_path.write_text(json.dumps(receipt, indent=2) + "\n")
    print(f"Reserved {name} ({code}) for {platform}. Failed attempts consume their number.", flush=True)
    try:
        if platform == "android":
            run([ROOT / "gradlew", ":composeApp:bundleRelease", f"-PAPP_VERSION_NAME={name}", f"-PAPP_VERSION_CODE={code}"])
            source = ROOT / "composeApp/build/outputs/bundle/release/composeApp-release.aab"
            artifact = output / f"dobify-{name}-{code}.aab"
            shutil.copy2(source, artifact)
        else:
            artifact = output / f"Dobify-{name}-{code}.xcarchive"
            run([
                "xcodebuild", "-project", ROOT / "iosApp/iosApp.xcodeproj", "-scheme", "iosApp",
                "-configuration", "Release", "-destination", "generic/platform=iOS",
                "-archivePath", artifact, "archive", f"MARKETING_VERSION={name}", f"CURRENT_PROJECT_VERSION={code}",
            ])
        actual = artifact_version(artifact, platform, tool)
        if actual != (name, str(code)):
            raise ValueError(f"Packaged version mismatch: expected {(name, str(code))}, got {actual}. Do not upload.")
        if git("rev-parse", "HEAD") != sha or git("status", "--porcelain"):
            raise ValueError("Source changed during the build. Do not upload; rebuild from a clean release checkout.")
        receipt.update(status="verified", artifact=str(artifact.relative_to(ROOT)))
        print(f"Verified {name} ({code}): {artifact}\nUpload manually; no store upload was performed.")
    except BaseException:
        receipt["status"] = "failed-do-not-upload"
        raise
    finally:
        receipt_path.write_text(json.dumps(receipt, indent=2) + "\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    title = commands.add_parser("check-title")
    title.add_argument("title", nargs="?")
    sync_parser = commands.add_parser("sync")
    sync_parser.add_argument("--check", action="store_true")
    commands.add_parser("release")
    build = commands.add_parser("build-store")
    build.add_argument("platform", choices=("android", "ios"))
    build.add_argument("--tag")
    args = parser.parse_args()
    if args.command == "check-title":
        value = args.title
        if value is None:
            value = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())["pull_request"]["title"]
        print(f"Valid PR title (release level {title_bump(value)}): {value}")
    elif args.command == "sync":
        sync(args.check)
    elif args.command == "release":
        publish_release(GitHub())
    else:
        store_build(GitHub(), args.platform, args.tag)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, RuntimeError, subprocess.CalledProcessError, OSError, KeyError) as error:
        print(f"Error: {error}", file=sys.stderr)
        sys.exit(1)
