#!/usr/bin/env python3
"""Actual guest/login/logout/navigation smoke using only an in-memory API fixture.

Build/install com.example.apptemplate.navtest with API_BASE_URL=http://127.0.0.1:18764
and APP_URL_SCHEME=poolnavtest first. Requires an unlocked English emulator.
Clears ONLY this fixed test package; never uses the real backend or accounts.
"""
import argparse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
import re
import subprocess
from threading import Thread
from urllib.parse import quote
import xml.etree.ElementTree as ET

PACKAGE = "com.example.apptemplate.navtest"
PORT = 18764
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--adb", default=os.path.expanduser("~/Library/Android/sdk/platform-tools/adb"))
parser.add_argument("--reset-fixture", action="store_true", required=True)
args = parser.parse_args()
fixture = {"verified": True, "available": True, "paths": []}


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *_):
        pass

    def respond(self, status, payload):
        body = json.dumps(payload).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def handle_request(self):
        fixture["paths"].append((self.command, self.path))
        user = {"id": "nav-fixture", "name": "Navigation Fixture", "email": "nav@example.invalid", "email_verified": fixture["verified"]}
        if not fixture["available"]:
            self.respond(503, {"message": "Fixture temporarily unavailable"})
        elif self.command == "POST" and self.path == "/api/auth/login":
            body = json.loads(self.rfile.read(int(self.headers.get("Content-Length", "0"))))
            if body.get("email") == user["email"] and body.get("password") == "FixtureOnly123":
                self.respond(200, {"token": "in-memory-navigation-fixture-only", "user": user})
            else:
                self.respond(422, {"message": "Use fixture credentials"})
        elif self.command == "GET" and self.path == "/api/me":
            self.respond(200, {"data": user})
        elif self.command == "POST" and self.path == "/api/auth/logout":
            self.respond(200, {"message": "Signed out"})
        else:
            self.respond(404, {"message": "Not a fixture endpoint"})

    do_GET = handle_request
    do_POST = handle_request


def adb(*parts):
    return subprocess.check_output([args.adb, *parts], text=True, timeout=30)


def shell(*parts):
    return adb("shell", *parts)


def tree():
    raw = adb("exec-out", "uiautomator", "dump", "/dev/tty")
    return ET.fromstring(raw[raw.index("<?xml"):raw.index("</hierarchy>") + 12])


def center(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    return (x1 + x2) // 2, (y1 + y2) // 2


def scroll(down):
    width, height = map(int, re.findall(r"\d+", shell("wm", "size"))[-2:])
    shell("input", "swipe", str(width // 2), str(int(height * (.75 if down else .3))),
          str(width // 2), str(int(height * (.3 if down else .75))), "250")


def find(label):
    for direction in (True, False):
        for _ in range(7):
            root = tree()
            if any(n.get("text") == "Save password to Google Password Manager?" for n in root.iter("node")):
                shell("input", "keyevent", "KEYCODE_BACK")
                continue
            nodes = [n for n in root.iter("node") if n.get("text") == label]
            if nodes:
                return nodes[0]
            scroll(direction)
    raise AssertionError(f"Missing {label!r}; visible={[n.get('text') for n in tree().iter('node') if n.get('text')]}")


def tap_node(node):
    shell("input", "tap", *map(str, center(node)))


def tap(label):
    tap_node(find(label))


def navigation_items(root, label):
    parents = {child: parent for parent in root.iter() for child in parent}
    result = []
    for node in root.iter("node"):
        if node.get("text") == label:
            ancestor = parents.get(node)
            while ancestor is not None:
                if ancestor.get("focusable") == "true":
                    result.append(ancestor)
                    break
                ancestor = parents.get(ancestor)
    return result


def tab(label):
    items = navigation_items(tree(), label)
    assert len(items) == 1, f"Expected exactly one navigation tab {label}"
    tap_node(items[0])


def assert_shell():
    root = tree()
    labels = [n.get("text") for n in root.iter("node") if n.get("text")]
    for label in ("Matches", "Account", "Settings"):
        tabs = navigation_items(root, label)
        assert len(tabs) == 1, (label, len(tabs), labels)
    assert "Home" not in labels and "Account (optional)" not in labels, labels


def enter(label, value):
    tap(label)
    shell("input", "text", value)
    shell("input", "keyevent", "KEYCODE_BACK")


def launch():
    shell("am", "start", "-W", "-n", f"{PACKAGE}/com.example.apptemplate.MainActivity")


def login():
    tab("Account")
    find("Sign in to continue")
    enter("Email", "nav@example.invalid")
    enter("Password", "FixtureOnly123")
    tap("Sign in")


server = ThreadingHTTPServer(("127.0.0.1", PORT), Handler)
worker = Thread(target=server.serve_forever, daemon=True)
reverse_created = False
try:
    assert f"tcp:{PORT}" not in adb("reverse", "--list"), "Fixture ADB reverse port already in use; preserve it"
    worker.start()
    adb("reverse", f"tcp:{PORT}", f"tcp:{PORT}")
    reverse_created = True
    shell("pm", "clear", PACKAGE)
    launch()
    find("Pool scoreboard")
    assert_shell()
    tab("Settings")
    find("Appearance")
    assert "Sign out" not in [n.get("text") for n in tree().iter("node")]
    assert_shell()
    tab("Matches")
    tap("New match")
    enter("Player 1", "Nav-Alex")
    enter("Player 2", "Nav-Sam")
    tab("Account")
    find("Sign in to continue")
    assert_shell()
    tab("Matches")
    # Switching to Account must not discard match setup.
    find("Nav-Alex")
    find("Nav-Sam")
    tap("Start match")
    tap("Rack won +1")
    login()
    find("Save profile")
    assert_shell()
    assert "Back to matches" not in [n.get("text") for n in tree().iter("node")]
    tab("Matches")
    find("In progress")
    find("1")
    assert_shell()
    tab("Settings")
    find("Sign out")
    assert_shell()
    tap("Sign out")
    find("Signed out.")
    assert_shell()
    tab("Account")
    find("Sign in to continue")
    tab("Matches")
    find("In progress")
    find("1")
    # A valid account link opens Account, not a separate navigation layout.
    link = "poolnavtest://account?url=" + quote(f"http://127.0.0.1:{PORT}/reset-password/FixtureToken?email=nav@example.invalid", safe="")
    shell("am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", link, PACKAGE)
    find("Account confirmation")
    assert_shell()
    tap("Return to app")
    find("Sign in to continue")
    fixture["verified"] = False
    login()
    find("Verify your email")
    assert_shell()
    tab("Matches")
    find("In progress")
    tab("Settings")
    tap("Sign out")
    fixture["verified"] = True
    login()
    find("Save profile")
    fixture["available"] = False
    shell("am", "force-stop", PACKAGE)
    launch()
    find("Pool scoreboard")
    assert_shell()
    tab("Account")
    find("Your saved session could not be checked. Connect and try again.")
    assert_shell()
    tab("Matches")
    find("Current match")
    find("1 : 0")
    fixture["available"] = True
    tab("Account")
    tap("Retry")
    find("Save profile")
    assert_shell()
    assert ("POST", "/api/auth/login") in fixture["paths"]
    assert ("POST", "/api/auth/logout") in fixture["paths"]
    assert not any(path == "/api/home" for _, path in fixture["paths"])
    print("PASS: one navigation shell for guest/login/logout/unverified/unavailable/deep links; setup and score preserved; no template Home API", flush=True)
finally:
    if reverse_created:
        adb("reverse", "--remove", f"tcp:{PORT}")
    if worker.is_alive():
        server.shutdown()
        worker.join(timeout=5)
    server.server_close()
