#!/usr/bin/env python3
"""Destructive only to the isolated M1 test package, never the normal app.

Build/install com.example.apptemplate.m1test first (see roadmap). Runs the real
Compose UI in airplane mode, restores the emulator's prior airplane setting,
and leaves its tiny history fixture installed for inspection. Requires adb.
"""
import argparse
import os
import re
import subprocess
import xml.etree.ElementTree as ET

PACKAGE = "com.example.apptemplate.m1test"
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--adb", default=os.path.expanduser("~/Library/Android/sdk/platform-tools/adb"))
parser.add_argument("--reset-fixture", action="store_true", required=True,
                    help="Explicitly allow clearing ONLY the isolated M1 test package")
args = parser.parse_args()


def adb(*parts):
    return subprocess.check_output([args.adb, *parts], text=True, timeout=30)


def shell(*parts):
    return adb("shell", *parts)


def tree():
    raw = adb("exec-out", "uiautomator", "dump", "/dev/tty")
    return ET.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>") + len("</hierarchy>")])


def texts(root=None):
    return [node.get("text") for node in (root if root is not None else tree()).iter("node") if node.get("text")]


def scroll(down):
    shell("input", "swipe", "540", "1900" if down else "650", "540", "650" if down else "1900", "250")


def top():
    for _ in range(4):
        scroll(False)


def find(text, occurrence=0):
    for direction in (True, False):
        for _ in range(8):
            root = tree()
            matches = [n for n in root.iter("node") if n.get("text") == text]
            if len(matches) > occurrence:
                return matches[occurrence]
            scroll(direction)
    raise AssertionError(f"Not found: {text!r} #{occurrence}; visible={texts()}")


def tap_node(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))


def tap(text, occurrence=0):
    tap_node(find(text, occurrence))


def assert_text(text):
    find(text)


def enter(label, value):
    tap(label)
    shell("input", "text", value)
    shell("input", "keyevent", "KEYCODE_BACK")


def launch():
    shell("am", "start", "-W", "-n", f"{PACKAGE}/com.example.apptemplate.MainActivity")


original_airplane = shell("settings", "get", "global", "airplane_mode_on").strip()
try:
    shell("pm", "clear", PACKAGE)
    shell("cmd", "connectivity", "airplane-mode", "enable")
    assert shell("settings", "get", "global", "airplane_mode_on").strip() == "1"
    launch()
    assert_text("Pool scoreboard")
    tap("New match")
    enter("Player 1", "M1-Alex")
    enter("Player 2", "M1-Sam")
    # Default is race-to-5; replace target with 2 through its real text field.
    target = find("Number of racks")
    tap_node(target)
    shell("input", "keyevent", "KEYCODE_MOVE_END")
    shell("input", "keyevent", "KEYCODE_DEL")
    shell("input", "text", "2")
    shell("input", "keyevent", "KEYCODE_BACK")
    tap("Start match")
    top()
    assert_text("8-ball · Race to 2")
    tap("Rack won +1", 0)
    tap("Record foul +1", 1)
    tap("Rack won +1", 1)
    tap("Undo last scoring action")
    tap("Pause match")
    writer_pid = shell("pidof", PACKAGE).strip()
    assert writer_pid
    shell("am", "force-stop", PACKAGE)
    launch()
    reader_pid = shell("pidof", PACKAGE).strip()
    assert reader_pid and writer_pid != reader_pid, (writer_pid, reader_pid)
    assert_text("Current match")
    assert_text("1 : 0")
    assert any(t.startswith("Paused · 8-ball · ") for t in texts())
    tap("Open scoreboard")
    assert_text("Fouls: 1")
    tap("Resume match")
    top()
    tap("Rack won +1", 0)
    assert_text("Target reached. Review or undo before finishing.")
    tap("Finish match")
    tap("Confirm")
    assert_text("Winner: M1-Alex")
    assert_text("5. M1-Alex: Rack won +1")
    assert_text("4. Undo last scoring action")
    top()
    tap("Back to matches")
    assert_text("2 : 0")
    tap("View result and scoring log")
    assert_text("Winner: M1-Alex")
    top()
    tap("Back to matches")
    tap("Account")
    assert_text("Sign in to continue")
    tap("Matches")
    assert_text("2 : 0")
    tap("New match")
    enter("Player 1", "M1-Tie-A")
    enter("Player 2", "M1-Tie-B")
    tap("House rules")
    tap("Open-ended")
    tap("Start match")
    tap("Finish match")
    tap("Confirm")
    assert_text("Tied result")
    top()
    tap("Back to matches")
    tap("New match")
    enter("Player 1", "M1-Abandon-A")
    enter("Player 2", "M1-Abandon-B")
    tap("9-ball")
    tap("Best of")
    tap("Start match")
    assert_text("9-ball · Best of 5")
    tap("Abandon match")
    tap("Confirm")
    assert_text("Abandoned")
    top()
    tap("Back to matches")
    assert_text("Local history")
    assert any(t.startswith("Abandoned · 9-ball · ") for t in texts())
    print(f"PASS: offline scoring/undo/pause/restart/resume/finish/history, account round-trip, open-ended tie, best-of/abandon; PIDs {writer_pid} -> {reader_pid}")
finally:
    shell("cmd", "connectivity", "airplane-mode", "enable" if original_airplane == "1" else "disable")
