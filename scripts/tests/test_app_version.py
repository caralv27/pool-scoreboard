import importlib.util
import io
import json
import os
from pathlib import Path
import plistlib
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch


SPEC = importlib.util.spec_from_file_location("app_version", Path(__file__).parents[1] / "app_version.py")
app = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(app)


class TitleTests(unittest.TestCase):
    def test_optional_scope_and_release_levels(self):
        cases = {
            "feat: add stock transfers": 2,
            "feat(inventory): add stock transfers": 2,
            "fix: receipt total": 1,
            "fix(checkout): receipt total": 1,
            "feat!: replace integration": 3,
            "fix(checkout)!: change integration": 3,
            "chore!: remove an old integration": 3,
            "chore(deps): update tooling": 0,
            "docs: update setup": 0,
            "perf: optimize lookup": 0,
            "feat: $(do-not-execute); add inventory": 2,
        }
        for title, expected in cases.items():
            with self.subTest(title=title):
                self.assertEqual(app.title_bump(title), expected)

    def test_invalid_titles(self):
        for title in ("feature: add stock", "bugfix: total", "feat:add stock", "feat: ", "feat(): stock", "Feat: stock", "feat: first\nfix: second"):
            with self.subTest(title=title), self.assertRaises(ValueError):
                app.title_bump(title)

    def test_version_bumps_and_validation(self):
        self.assertEqual(app.next_version("1.7.9", 0), "1.7.9")
        self.assertEqual(app.next_version("1.7.9", 1), "1.7.10")
        self.assertEqual(app.next_version("1.7.9", 2), "1.8.0")
        self.assertEqual(app.next_version("1.7.9", 3), "2.0.0")
        for value in ("01.7.0", "1.7", "1.7.0-beta", "1.7.-1"):
            with self.assertRaises(ValueError):
                app.version_tuple(value)
        for value in (0, "01", -1, "1.2", 2_100_000_001):
            with self.assertRaises(ValueError):
                app.build_number(value)

    def test_settings_do_not_consume_another_line(self):
        with self.assertRaises(ValueError):
            app.setting("APP_VERSION_CODE=\n10049\n", "APP_VERSION_CODE")

    def test_title_check_reads_json_without_shell_interpolation(self):
        with tempfile.TemporaryDirectory(prefix="dobify-pr-title-test-") as temp:
            event = Path(temp) / "event.json"
            event.write_text(json.dumps({"pull_request": {"title": "feat(inventory): $(not-a-command)"}}))
            with patch.dict(os.environ, {"GITHUB_EVENT_PATH": str(event)}), patch.object(sys, "argv", ["app_version.py", "check-title"]), patch("sys.stdout", new_callable=io.StringIO) as output:
                app.main()
            self.assertIn("Valid PR title", output.getvalue())

    def test_repository_guard_accepts_origin_forms_and_rejects_other_counters(self):
        config = {"repository": "dobify/dobify-pos-kmp"}
        with patch.object(app, "CONFIG", config), patch.dict(os.environ, {"GH_REPO": "dobify/dobify-pos-kmp"}):
            for origin in ("git@github.com:dobify/dobify-pos-kmp.git", "https://github.com/dobify/dobify-pos-kmp", "ssh://git@github.com/dobify/dobify-pos-kmp.git"):
                with patch.object(app, "git", return_value=origin):
                    self.assertEqual(app.GitHub().repository, "dobify/dobify-pos-kmp")
            with patch.object(app, "git", return_value="git@github.com:someone/fork.git"), self.assertRaises(ValueError):
                app.GitHub()
            with patch.object(app, "git", return_value="git@github.com:dobify/dobify-pos-kmp.git"), patch.dict(os.environ, {"GH_REPO": "someone/fork"}), self.assertRaises(ValueError):
                app.GitHub()


class FakeGitHub(app.GitHub):
    """GitHub Git endpoints backed by an isolated local bare Git repository."""

    def __init__(self, remote):
        self.repository = "example/app"
        self.remote = remote
        self.titles = {}
        self.releases = {}
        self.floor = "10049"
        self.fail_once = None
        self.race_once = None
        self.collide_once = False
        self.calls = []

    def g(self, *args, input=None, env=None):
        result = subprocess.run(
            ["git", "--git-dir", str(self.remote), *args], input=input,
            text=True, capture_output=True, check=True, env=env,
        )
        return result.stdout.strip()

    def object(self, ref):
        try:
            sha = self.g("rev-parse", "--verify", ref)
        except subprocess.CalledProcessError:
            raise app.GitHubError(404, "Not found")
        return {"sha": sha, "type": self.g("cat-file", "-t", sha)}

    def api(self, path, data=None, method=None, paginate=False):
        self.calls.append((path, data))
        if self.fail_once == path:
            self.fail_once = None
            raise app.GitHubError(503, "Simulated interruption")
        if path == "actions/variables/STORE_BUILD_NUMBER_FLOOR":
            if self.floor is None:
                raise app.GitHubError(404, "No variable")
            return {"value": self.floor}
        if path.startswith("git/matching-refs/tags/store-build/"):
            refs = self.g("for-each-ref", "--format=%(refname)", "refs/tags/store-build/").splitlines()
            result = [{"ref": ref, "object": self.object(ref)} for ref in refs]
            return [result] if paginate else result
        if path.startswith("commits/") and "/pulls" in path:
            sha = path.split("/")[1]
            title = self.titles.get(sha)
            result = [] if title is None else [{
                "title": title, "merged_at": "2026-12-21T00:00:00Z",
                "base": {"ref": "develop"}, "merge_commit_sha": sha,
            }]
            return [result] if paginate else result
        if path.startswith("git/ref/"):
            return {"object": self.object("refs/" + path.removeprefix("git/ref/"))}
        if path == "git/tags":
            content = (
                f"object {data['object']}\ntype commit\ntag {data['tag']}\n"
                f"tagger Test <test@example.test> 1700000000 +0000\n\n{data['message']}"
            )
            return {"sha": self.g("hash-object", "-w", "-t", "tag", "--stdin", input=content)}
        if path.startswith("git/tags/"):
            content = self.g("cat-file", "-p", path.split("/")[-1])
            return {"object": {"sha": content.splitlines()[0].split()[1], "type": "commit"}}
        if path == "git/refs":
            exists = self.optional("git/ref/" + data["ref"].removeprefix("refs/"))
            if self.collide_once and data["ref"].startswith("refs/tags/store-build/"):
                self.collide_once = False
                self.g("update-ref", data["ref"], data["sha"])
                exists = True
            if exists:
                raise app.GitHubError(422, "Reference already exists")
            self.g("update-ref", data["ref"], data["sha"])
            return {}
        if path.startswith("git/commits/"):
            sha = path.split("/")[-1]
            return {"tree": {"sha": self.g("rev-parse", f"{sha}^{{tree}}")}}
        if path == "git/trees":
            env = dict(os.environ, GIT_INDEX_FILE=str(self.remote.parent / "tree-index"))
            self.g("read-tree", data["base_tree"], env=env)
            for file in data["tree"]:
                blob = self.g("hash-object", "-w", "--stdin", input=file["content"])
                self.g("update-index", "--add", "--cacheinfo", f"100644,{blob},{file['path']}", env=env)
            return {"sha": self.g("write-tree", env=env)}
        if path == "git/commits":
            env = dict(os.environ, GIT_AUTHOR_NAME="Release bot", GIT_COMMITTER_NAME="Release bot", GIT_AUTHOR_EMAIL="bot@example.test", GIT_COMMITTER_EMAIL="bot@example.test")
            return {"sha": self.g("commit-tree", data["tree"], "-p", data["parents"][0], input=data["message"], env=env)}
        if path == "git/refs/heads/develop":
            if self.race_once:
                self.race_once()
                self.race_once = None
                raise app.GitHubError(422, "Update is not a fast forward")
            old = self.g("rev-parse", "refs/heads/develop")
            self.g("merge-base", "--is-ancestor", old, data["sha"])
            self.g("update-ref", "refs/heads/develop", data["sha"], old)
            return {}
        if path.startswith("releases/tags/"):
            tag = path.removeprefix("releases/tags/")
            if tag not in self.releases:
                raise app.GitHubError(404, "No release")
            return self.releases[tag]
        if path == "releases/generate-notes":
            return {"body": f"Changes since {data['previous_tag_name']}"}
        if path == "releases":
            result = dict(data, html_url=f"https://example.test/releases/{data['tag_name']}")
            self.releases[data["tag_name"]] = result
            return result
        raise AssertionError(f"Unhandled fake API endpoint: {path}")


class RepositoryTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix="dobify-versioning-test-")
        self.addCleanup(self.temp.cleanup)
        directory = Path(self.temp.name)
        self.root = directory / "checkout"
        self.root.mkdir()
        remote = directory / "origin.git"
        subprocess.run(["git", "init", "--bare", "--initial-branch=develop", remote], check=True, capture_output=True)
        self.patch_root = patch.object(app, "ROOT", self.root)
        self.patch_root.start()
        self.addCleanup(self.patch_root.stop)
        app.git("init", "--initial-branch=develop")
        app.git("config", "user.name", "Test")
        app.git("config", "user.email", "test@example.test")
        app.git("remote", "add", "origin", str(remote))
        for path, text in {
            app.PROPERTIES: "#App Version\nAPP_VERSION_NAME=1.7.0\nAPP_VERSION_CODE=10049\n",
            app.XCCONFIG: "TEAM_ID=keep-me\nCURRENT_PROJECT_VERSION=10049\nMARKETING_VERSION=1.7.0\nOTHER_LDFLAGS=$(inherited) -lsqlite3\n",
            app.PROJECT: "// No version overrides\n",
            ".gitignore": ".app-build/\n**/build/\n",
        }.items():
            file = self.root / path
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text(text)
        app.git("add", ".")
        app.git("commit", "-m", "baseline")
        self.baseline = app.git("rev-parse", "HEAD")
        app.git("push", "origin", "develop")
        self.github = FakeGitHub(remote)
        self.config = patch.object(app, "CONFIG", {"release_branch": "develop", "baseline_commit": self.baseline, "baseline_version": "1.7.0"})
        self.config.start()
        self.addCleanup(self.config.stop)
        self.stdout = patch("sys.stdout", new_callable=io.StringIO)
        self.stdout.start()
        self.addCleanup(self.stdout.stop)
        self.pr_count = 0

    def pr(self, title, subject="developer work in progress"):
        # Mimics the first-parent PR commit. Release metadata comes from the PR
        # title, not its branch or the developer's individual commit messages.
        self.pr_count += 1
        (self.root / "feature.txt").write_text(str(self.pr_count))
        app.git("add", "feature.txt")
        app.git("commit", "-m", subject)
        sha = app.git("rev-parse", "HEAD")
        app.git("push", "origin", "develop")
        self.github.titles[sha] = title
        return sha

    def remote_head(self):
        return self.github.g("rev-parse", "refs/heads/develop")

    def checkout_release(self):
        app.git("fetch", "origin", "develop", "--tags")
        app.git("switch", "--detach", self.remote_head())

    def test_sync_is_idempotent_and_preserves_other_settings(self):
        path = self.root / app.PROPERTIES
        path.write_text(path.read_text().replace("1.7.0", "1.8.0").replace("10049", "10050"))
        with self.assertRaises(ValueError):
            app.sync(check=True)
        app.sync()
        once = (self.root / app.XCCONFIG).read_text()
        app.sync()
        self.assertEqual(once, (self.root / app.XCCONFIG).read_text())
        self.assertIn("TEAM_ID=keep-me", once)
        self.assertIn("OTHER_LDFLAGS=$(inherited) -lsqlite3", once)
        self.assertEqual(app.check_sync(app.read_local), ("1.8.0", 10050))

    def test_sync_rejects_duplicates_and_xcode_overrides_without_writing(self):
        ios = (self.root / app.XCCONFIG).read_text()
        props = self.root / app.PROPERTIES
        props.write_text(props.read_text() + "APP_VERSION_NAME=9.0.0\n")
        with self.assertRaises(ValueError):
            app.sync()
        self.assertEqual((self.root / app.XCCONFIG).read_text(), ios)
        props.write_text(props.read_text().removesuffix("APP_VERSION_NAME=9.0.0\n"))
        (self.root / app.PROJECT).write_text("MARKETING_VERSION = 1.7.0;\n")
        with self.assertRaises(ValueError):
            app.sync()
        self.assertEqual((self.root / app.XCCONFIG).read_text(), ios)

    def test_highest_pr_bump_updates_both_files_and_publishes_once(self):
        self.pr("fix(checkout): receipt total")
        self.pr("feat: stock transfers")
        self.pr("docs: setup")
        app.publish_release(self.github)
        sha = self.remote_head()
        self.assertEqual(self.github.g("show", f"{sha}:{app.PROPERTIES}"), "#App Version\nAPP_VERSION_NAME=1.8.0\nAPP_VERSION_CODE=10049")
        self.assertIn("MARKETING_VERSION=1.8.0", self.github.g("show", f"{sha}:{app.XCCONFIG}"))
        self.assertEqual(self.github.g("rev-parse", "v1.8.0"), sha)
        self.assertEqual(set(self.github.releases), {"v1.8.0"})
        app.publish_release(self.github)
        self.assertEqual(self.remote_head(), sha)
        self.assertEqual(set(self.github.releases), {"v1.8.0"})

    def test_nonbreaking_maintenance_does_not_release(self):
        sha = self.pr("chore(deps): tooling")
        app.publish_release(self.github)
        self.assertEqual(self.remote_head(), sha)
        self.assertFalse(self.github.releases)
        self.assertEqual(self.github.g("tag", "--list"), "")

    def test_actual_merge_commit_uses_pr_title_and_ignores_feature_wip_commits(self):
        app.git("switch", "-c", "anything-goes")
        (self.root / "feature.txt").write_text("feature")
        app.git("add", "feature.txt")
        app.git("commit", "-m", "wip with a nonconventional title")
        app.git("switch", "develop")
        app.git("merge", "--no-ff", "anything-goes", "-m", "Merge pull request #1 from anything-goes")
        sha = app.git("rev-parse", "HEAD")
        app.git("push", "origin", "develop")
        self.github.titles[sha] = "feat(inventory): stock transfers"
        app.publish_release(self.github)
        self.assertEqual(set(self.github.releases), {"v1.8.0"})

    def test_breaking_change_on_any_supported_type_is_major(self):
        self.pr("chore(checkout)!: remove old integration")
        app.publish_release(self.github)
        self.assertIn("v2.0.0", self.github.releases)

    def test_invalid_title_blocks_release_but_editing_existing_pr_recovers(self):
        sha = self.pr("add stock transfers")
        with self.assertRaisesRegex(ValueError, "Edit this PR's title"):
            app.publish_release(self.github)
        self.assertEqual(self.remote_head(), sha)
        self.github.titles[sha] = "feat(inventory): add stock transfers"
        app.publish_release(self.github)
        self.assertIn("v1.8.0", self.github.releases)

    def test_direct_push_is_not_silently_released(self):
        sha = self.pr("fix: total")
        del self.github.titles[sha]
        with self.assertRaisesRegex(ValueError, "Direct pushes"):
            app.publish_release(self.github)
        self.assertEqual(self.remote_head(), sha)

    def test_recover_after_branch_update_before_tag(self):
        self.pr("fix: receipt")
        self.github.fail_once = "git/refs"  # Fails initial baseline-tag creation.
        with self.assertRaises(app.GitHubError):
            app.publish_release(self.github)
        pending = self.remote_head()
        self.assertIn("App-Version-Release: v1.7.1", self.github.g("show", "-s", "--format=%B", pending))
        app.publish_release(self.github)
        self.assertEqual(self.remote_head(), pending)
        self.assertEqual(set(self.github.releases), {"v1.7.1"})

    def test_recover_after_tag_before_release(self):
        self.pr("fix: receipt")
        self.github.fail_once = "releases"
        with self.assertRaises(app.GitHubError):
            app.publish_release(self.github)
        pending = self.remote_head()
        app.publish_release(self.github)
        self.assertEqual(self.remote_head(), pending)
        self.assertEqual(set(self.github.releases), {"v1.7.1"})

    def test_release_refuses_overwriting_a_conflicting_tag(self):
        self.github.ensure_tag("v1.7.0", self.baseline)
        sha = self.pr("fix: receipt")
        with self.assertRaisesRegex(ValueError, "will not be overwritten"):
            self.github.ensure_tag("v1.7.0", sha)
        self.assertEqual(self.github.g("rev-parse", "v1.7.0"), self.baseline)

    def test_successive_releases_use_previous_release_as_baseline(self):
        self.pr("fix: receipt")
        app.publish_release(self.github)
        self.checkout_release()
        app.git("switch", "-C", "develop", self.remote_head())
        self.pr("feat(inventory): stock transfers")
        app.publish_release(self.github)
        self.assertEqual(set(self.github.releases), {"v1.7.1", "v1.8.0"})
        self.assertIn("Changes since v1.7.1", self.github.releases["v1.8.0"]["body"])

    def test_manual_version_drift_is_not_silently_overwritten(self):
        for path, key in ((app.PROPERTIES, "APP_VERSION_NAME"), (app.XCCONFIG, "MARKETING_VERSION")):
            file = self.root / path
            file.write_text(app.replace_setting(file.read_text(), key, "9.0.0"))
        app.git("add", ".")
        app.git("commit", "-m", "manual version edit")
        sha = app.git("rev-parse", "HEAD")
        app.git("push", "origin", "develop")
        self.github.titles[sha] = "fix: receipt"
        with self.assertRaisesRegex(ValueError, "differs from release history"):
            app.publish_release(self.github)
        self.assertEqual(self.remote_head(), sha)

    def test_concurrent_pr_merge_retries_without_losing_changes(self):
        self.pr("fix: receipt")
        self.github.race_once = lambda: self.pr("feat(inventory): stock transfers")
        app.publish_release(self.github)
        self.assertEqual(set(self.github.releases), {"v1.8.0"})
        sha = self.remote_head()
        self.assertEqual(self.github.g("show", f"{sha}:feature.txt"), "2")

    def test_allocator_requires_confirmed_floor(self):
        self.github.floor = None
        with self.assertRaisesRegex(ValueError, "disabled until"):
            app.reserve_build(self.github, self.baseline, "1.7.0", "android", 10049)
        self.assertEqual(self.github.g("tag", "--list"), "")
        self.github.floor = "10048"
        with self.assertRaisesRegex(ValueError, "at least"):
            app.reserve_build(self.github, self.baseline, "1.7.0", "android", 10049)

    def test_allocator_is_monotonic_across_platforms_versions_and_collisions(self):
        self.assertEqual(app.reserve_build(self.github, self.baseline, "1.7.0", "android", 10049), 10050)
        self.github.collide_once = True
        self.assertEqual(app.reserve_build(self.github, self.baseline, "1.7.0", "ios", 10049), 10052)
        self.assertEqual(app.reserve_build(self.github, self.baseline, "1.8.0", "android", 10049), 10053)
        self.github.floor = "20000"  # Recover after an external/manual upload.
        self.assertEqual(app.reserve_build(self.github, self.baseline, "1.8.0", "ios", 10049), 20001)

    def test_store_build_rejects_dirty_checkout_before_reserving(self):
        (self.root / "uncommitted.txt").write_text("preserve")
        with self.assertRaisesRegex(ValueError, "clean, committed"):
            app.store_build(self.github, "android")
        self.assertFalse(self.github.calls)

    def test_store_build_rejects_wrong_release_commit_before_reserving(self):
        self.pr("fix: receipt")
        app.publish_release(self.github)
        self.checkout_release()
        # A new PR is not a published release, even though its version text matches.
        app.git("switch", "-C", "develop", self.remote_head())
        self.pr("chore: docs")
        with self.assertRaisesRegex(ValueError, "HEAD must exactly match"):
            app.store_build(self.github, "android")
        self.assertFalse(any(path.startswith("git/matching-refs") for path, _ in self.github.calls))

    def test_store_build_preflights_artifact_verifier_before_reserving(self):
        self.pr("fix: receipt")
        app.publish_release(self.github)
        self.checkout_release()
        with patch.object(app, "android_tool", side_effect=ValueError("bundletool missing")):
            with self.assertRaisesRegex(ValueError, "bundletool missing"):
                app.store_build(self.github, "android")
        self.assertFalse(any(path.startswith("git/matching-refs") for path, _ in self.github.calls))

    def test_local_android_build_uses_reserved_values_and_verifies_final_artifact(self):
        self.pr("fix: receipt")
        app.publish_release(self.github)
        self.checkout_release()
        real_run = app.run

        def fake_build(args, **kwargs):
            if str(args[0]).endswith("gradlew"):
                self.assertIn("-PAPP_VERSION_CODE=10050", args)
                self.assertIn("-PAPP_VERSION_NAME=1.7.1", args)
                aab = self.root / "composeApp/build/outputs/bundle/release/composeApp-release.aab"
                aab.parent.mkdir(parents=True)
                aab.write_bytes(b"fixture AAB; bundletool is mocked")
                return subprocess.CompletedProcess(args, 0)
            if args[0] == "bundletool":
                value = "1.7.1" if "versionName" in args[-1] else "10050"
                return subprocess.CompletedProcess(args, 0, value + "\n")
            return real_run(args, **kwargs)

        with patch.object(app, "android_tool", return_value=["bundletool"]), patch.object(app, "run", side_effect=fake_build):
            app.store_build(self.github, "android")
        receipt = json.loads((self.root / ".app-build/10050/build.json").read_text())
        self.assertEqual(receipt["status"], "verified")
        self.assertEqual(receipt["commit"], self.remote_head())
        self.assertTrue((self.root / receipt["artifact"]).is_file())

    def test_packaging_mismatch_consumes_number_and_marks_failure(self):
        self.pr("fix: receipt")
        app.publish_release(self.github)
        self.checkout_release()
        original = app.run

        def invoke(args, **kwargs):
            if args[0] == "xcodebuild":
                return subprocess.CompletedProcess(args, 0)
            return original(args, **kwargs)

        with patch.object(app.shutil, "which", return_value="xcodebuild"), patch.object(app, "run", side_effect=invoke):
            with patch.object(app, "artifact_version", return_value=("1.7.1", "10049")):
                with self.assertRaisesRegex(ValueError, "Do not upload"):
                    app.store_build(self.github, "ios")
        receipt = json.loads((self.root / ".app-build/10050/build.json").read_text())
        self.assertEqual(receipt["status"], "failed-do-not-upload")
        self.assertEqual(app.reserve_build(self.github, self.remote_head(), "1.7.1", "ios", 10049), 10051)

    def test_binary_ios_archive_plist_is_verified(self):
        archive = self.root / "fixture.xcarchive"
        info = archive / "Products/Applications/Dobify.app/Info.plist"
        info.parent.mkdir(parents=True)
        with info.open("wb") as stream:
            plistlib.dump({"CFBundleShortVersionString": "1.7.1", "CFBundleVersion": "10050"}, stream, fmt=plistlib.FMT_BINARY)
        self.assertEqual(app.artifact_version(archive, "ios"), ("1.7.1", "10050"))

    def test_source_edits_during_build_invalidate_receipt(self):
        self.pr("fix: receipt")
        app.publish_release(self.github)
        self.checkout_release()
        original = app.run

        def invoke(args, **kwargs):
            if args[0] == "xcodebuild":
                self.assertIn("MARKETING_VERSION=1.7.1", args)
                self.assertIn("CURRENT_PROJECT_VERSION=10050", args)
                (self.root / "feature.txt").write_text("modified during archive")
                return subprocess.CompletedProcess(args, 0)
            return original(args, **kwargs)

        with patch.object(app.shutil, "which", return_value="xcodebuild"), patch.object(app, "run", side_effect=invoke), patch.object(app, "artifact_version", return_value=("1.7.1", "10050")):
            with self.assertRaisesRegex(ValueError, "Source changed"):
                app.store_build(self.github, "ios")
        receipt = json.loads((self.root / ".app-build/10050/build.json").read_text())
        self.assertEqual(receipt["status"], "failed-do-not-upload")


if __name__ == "__main__":
    unittest.main()
