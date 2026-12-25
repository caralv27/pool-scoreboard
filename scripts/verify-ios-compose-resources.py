#!/usr/bin/env python3
"""Verify iOS build-phase dispatch and Compose resource packaging.

Uses fresh temporary app-bundle directories, not installed apps or user data.
By default runs resource sync only; --with-framework also runs the actual build
phase, assembles the Kotlin framework and links the real Swift app entry.
Requires macOS, plutil, xcodegen, JDK, Android SDK, and Gradle dependencies.
"""
import argparse
import base64
import hashlib
import json
import os
import re
from pathlib import Path
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
TEMP_ROOT = Path("/private/var/folders/d_/xx5zg0916s1c4wmltpdnmqnh0000gn/T/opencode")
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--with-framework", action="store_true", help="Also assemble framework and typecheck Swift; may take several minutes")
parser.add_argument("--platform", choices=("all", "iphoneos", "iphonesimulator"), default="all")
args = parser.parse_args()


def output(*args):
    return subprocess.check_output(args, cwd=ROOT, text=True)


project = json.loads(output("plutil", "-convert", "json", "-o", "-", str(ROOT / "iosApp/AppTemplate.xcodeproj/project.pbxproj")))
phase = next(item["shellScript"] for item in project["objects"].values() if item.get("name") == "Build Kotlin framework")
spec = json.loads(output("xcodegen", "dump", "--spec", "iosApp/project.yml", "--type", "json"))
assert phase == spec["targets"]["AppTemplate"]["preBuildScripts"][0]["script"], "XcodeGen spec and build phase differ"
objects = project["objects"]
app = next(item for item in objects.values() if item.get("isa") == "PBXNativeTarget" and item.get("name") == "AppTemplate")
framework_path = "../shared/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)/AppTemplate.framework/AppTemplate"
dependency = next(item for item in spec["targets"]["AppTemplate"]["dependencies"] if item.get("framework") == framework_path)
assert dependency["embed"] is False, "Static framework must be linked, not embedded"
linked = [objects[objects[file]["fileRef"]] for phase_id in app["buildPhases"]
          if objects[phase_id]["isa"] == "PBXFrameworksBuildPhase" for file in objects[phase_id]["files"]]
assert any(item["path"] == framework_path and item["sourceTree"] == "SOURCE_ROOT" for item in linked), "Kotlin framework must be an explicit app link dependency"
script_phase = next(objects[item] for item in app["buildPhases"] if objects[item].get("name") == "Build Kotlin framework")
assert script_phase["outputPaths"] == spec["targets"]["AppTemplate"]["preBuildScripts"][0]["outputFiles"]
assert "$(SRCROOT)/" + framework_path in script_phase["outputPaths"], "Framework producer output must be declared to Xcode"
stamp_output = "$(DERIVED_FILE_DIR)/KotlinFrameworkBuild.swift"
assert stamp_output in script_phase["outputPaths"], "Framework fingerprint source must be a build-script output"
sources = [objects[objects[file]["fileRef"]] for phase_id in app["buildPhases"]
           if objects[phase_id]["isa"] == "PBXSourcesBuildPhase" for file in objects[phase_id]["files"]]
assert any(item.get("path") == "KotlinFrameworkBuild.swift" and item.get("sourceTree") == "DERIVED_FILE_DIR" for item in sources), "Generated framework fingerprint must be compiled into the app"
assert any(item.get("path") == stamp_output for item in spec["targets"]["AppTemplate"]["sources"]), "XcodeGen must include generated fingerprint source"
print("PASS: static framework has explicit link dependency and matching build-phase output", flush=True)

with tempfile.TemporaryDirectory(prefix="pool-ios-dispatch-", dir=TEMP_ROOT if TEMP_ROOT.is_dir() else None) as directory:
    # Exercise both dispatch paths without linking/signing, including failure
    # propagation and shell argument quoting in a checkout containing spaces.
    fixture = Path(directory) / "checkout with spaces"
    (fixture / "iosApp").mkdir(parents=True)
    gradlew = fixture / "gradlew"
    gradlew.write_text('#!/bin/sh\nprintf "%s\\n" "$@"\nexit "${FAKE_EXIT_CODE:-0}"\n')
    gradlew.chmod(0o700)
    archive = fixture / "shared/build/xcode-frameworks/Debug/iphoneos-test/AppTemplate.framework/AppTemplate"
    archive.parent.mkdir(parents=True)
    archive.write_bytes(b"initial-framework-fixture")
    derived = fixture / "derived sources"
    stamp = derived / "KotlinFrameworkBuild.swift"
    for override in ("YES", "NO"):
        env = dict(os.environ, SRCROOT=str(fixture / "iosApp"), APP_URL_SCHEME="pooltest",
                   API_BASE_URL="https://api.example.invalid", OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED=override,
                   CONFIGURATION="Debug", SDK_NAME="iphoneos-test", DERIVED_FILE_DIR=str(derived))
        result = subprocess.run(["/bin/sh", str(ROOT / "scripts/build-ios-framework.sh")], env=env,
                                check=True, capture_output=True, text=True)
        arguments = result.stdout.splitlines()
        assert ":shared:verifyIosComposeResources" in arguments
        assert ":shared:embedAndSignAppleFrameworkForXcode" in arguments, "IDE override must not skip framework assembly after clean"
        assert str(fixture / "iosApp/..") in arguments
        assert "-PAPP_URL_SCHEME=pooltest" in arguments
        assert "-PAPI_BASE_URL=https://api.example.invalid" in arguments
        assert hashlib.sha256(archive.read_bytes()).hexdigest() in stamp.read_text()
        unchanged_mtime = stamp.stat().st_mtime_ns
        subprocess.run(["/bin/sh", str(ROOT / "scripts/build-ios-framework.sh")], env=env,
                       check=True, capture_output=True, text=True)
        assert stamp.stat().st_mtime_ns == unchanged_mtime, "Unchanged framework must not rewrite generated Swift"
        previous = stamp.read_bytes()
        archive.write_bytes(archive.read_bytes() + b"-changed")
        subprocess.run(["/bin/sh", str(ROOT / "scripts/build-ios-framework.sh")], env=env,
                       check=True, capture_output=True, text=True)
        assert stamp.read_bytes() != previous, "Changed framework must invalidate generated Swift/link input"
        assert hashlib.sha256(archive.read_bytes()).hexdigest() in stamp.read_text()
        env["FAKE_EXIT_CODE"] = "17"
        failed = subprocess.run(["/bin/sh", str(ROOT / "scripts/build-ios-framework.sh")], env=env,
                                capture_output=True, text=True)
        assert failed.returncode == 17, "Build phase swallowed a Gradle failure"
    print("PASS: Xcode/IDE dispatch, quoting, Gradle failure propagation, and changed/unchanged framework fingerprint source", flush=True)

platforms = ("iphoneos", "iphonesimulator") if args.platform == "all" else (args.platform,)
for platform in platforms:
    with tempfile.TemporaryDirectory(prefix=f"pool-ios-resources-{platform}-", dir=TEMP_ROOT if TEMP_ROOT.is_dir() else None) as directory:
        sdk_path = output("xcrun", "--sdk", platform, "--show-sdk-path").strip() if args.with_framework else None
        sdk_name = Path(sdk_path).stem.lower() if sdk_path else platform
        env = dict(os.environ, SRCROOT=str(ROOT / "iosApp"),
                   OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED="YES", CONFIGURATION="Debug",
                   PLATFORM_NAME=platform, SDK_NAME=sdk_name, ARCHS="arm64", ENABLE_USER_SCRIPT_SANDBOXING="NO",
                   BUILT_PRODUCTS_DIR=directory, UNLOCALIZED_RESOURCES_FOLDER_PATH="AppTemplate.app",
                    TARGET_BUILD_DIR=directory, FRAMEWORKS_FOLDER_PATH="AppTemplate.app/Frameworks",
                   DERIVED_FILE_DIR=str(Path(directory) / "DerivedSources"),
                   APP_URL_SCHEME="apptemplate")
        # Never sign a framework or touch provisioning during this local check.
        env.pop("EXPANDED_CODE_SIGN_IDENTITY", None)
        if args.with_framework:
            subprocess.run(["/bin/sh", "-c", phase], cwd=ROOT, env=env, check=True, timeout=900)
            search_path = ROOT / "shared/build/xcode-frameworks/Debug" / sdk_name
            framework = search_path / "AppTemplate.framework"
            for relative in ("AppTemplate", "Modules/module.modulemap", "Headers/AppTemplate.h"):
                path = framework / relative
                assert path.is_file() and path.stat().st_size > 0, f"Missing framework component: {path}"
            target = "arm64-apple-ios16.0" + ("-simulator" if platform == "iphonesimulator" else "")
            executable = Path(directory) / "AppTemplate"
            subprocess.run(["xcrun", "--sdk", platform, "swiftc", "-module-name", "AppTemplateHost", "-parse-as-library", "-sdk", sdk_path,
                            "-target", target, "-F", str(search_path), "-module-cache-path", str(Path(directory) / "ModuleCache"),
                            str(framework / "AppTemplate"), "-lsqlite3", str(ROOT / "iosApp/iosApp/iOSApp.swift"),
                            str(Path(env["DERIVED_FILE_DIR"]) / "KotlinFrameworkBuild.swift"), "-o", str(executable)],
                           cwd=ROOT, env=dict(os.environ, SDKROOT=sdk_path), check=True, timeout=180)
            config = (ROOT / "shared/build/generated/config/commonMain/com/example/apptemplate/TemplateConfig.kt").read_text()
            origin = re.search(r'apiBaseUrl = "([^"]+)"', config).group(1)
            assert origin.encode("utf-16le") in executable.read_bytes(), "Linked app does not contain generated API origin"
            fingerprint = hashlib.sha256((framework / "AppTemplate").read_bytes()).hexdigest()
            assert fingerprint.encode() in executable.read_bytes(), "Linked app must contain current framework fingerprint"
            print(f"PASS: {platform}/arm64 assembles framework, links actual Swift entry and includes configured origin {origin}", flush=True)
        else:
            subprocess.run([str(ROOT / "gradlew"), ":shared:verifyIosComposeResources", "--offline", "--quiet",
                            "-Dorg.gradle.vfs.watch=false"], cwd=ROOT, env=env, check=True, timeout=180)
        resources = Path(directory) / "AppTemplate.app/compose-resources/composeResources/com.example.apptemplate.design.resources"
        for qualifier in ("values", "values-es"):
            for name in ("strings", "match_strings"):
                path = resources / qualifier / f"{name}.commonMain.cvr"
                assert path.is_file() and path.stat().st_size > 0, f"Missing packaged resource: {path}"
        # Reproduce the runtime's offset/size reads, not just file existence.
        # Mixing old compiled accessors with new CVRs can include a newline
        # after Base64 padding and crash composition despite valid whole files.
        generated = ROOT / "core/designsystem/build/generated/compose/resourceGenerator/kotlin/commonMainResourceAccessors"
        checked = 0
        for accessor in generated.rglob("String*.kt"):
            text = accessor.read_text()
            for qualifier, name, offset, size in re.findall(
                r'"\$\{MD\}(values(?:-es)?)/(\w+)\.commonMain\.cvr", (\d+), (\d+)', text
            ):
                path = resources / qualifier / f"{name}.commonMain.cvr"
                record = path.read_bytes()[int(offset):int(offset) + int(size)]
                parts = record.split(b"|")
                assert len(parts) == 3 and parts[0] == b"string", f"Invalid string slice in {path}: {record!r}"
                decoded = base64.b64decode(parts[2], validate=True).decode()
                source = ROOT / f"core/designsystem/src/commonMain/composeResources/{qualifier}/{name}.xml"
                strings = {item.attrib["name"]: item.text or "" for item in ET.parse(source).getroot()}
                assert decoded == strings[parts[1].decode()], f"Wrong resource slice in {path}: {record!r}"
                checked += 1
        assert checked > 0, "No generated string offsets verified"
        print(f"PASS: {platform}/arm64 decodes {checked} packaged strings at generated byte offsets", flush=True)
        print(f"PASS: {platform}/arm64 packages all four default/Spanish string bundles", flush=True)
