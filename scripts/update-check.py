#!/usr/bin/env python3
"""Installs an older release, uses it, and installs the new version over it. Temporary, not for main.

Usage: update-check.py OLD.apk NEW.apk FOLDER_FOR_PICTURES
"""

import importlib.util
import re
import sys
import time
from pathlib import Path

path = Path(__file__).with_name("ci-release-check.py")
spec = importlib.util.spec_from_file_location("release_check", path)
release_check = importlib.util.module_from_spec(spec)
spec.loader.exec_module(release_check)
APP = release_check.APP


def version(trial):
    found = re.search(r"versionName=(\S+)", trial.shell(f"dumpsys package {APP}"))
    return found.group(1) if found else "none"


def main(old, new, folder):
    trial = release_check.Trial(Path(folder))
    print(trial.adb("install", old).decode(errors="replace").strip(), flush=True)
    print(f"Installed: {version(trial)}", flush=True)
    trial.shell("settings put system accelerometer_rotation 0")
    trial.open()

    # Fills the database: rankings, a series with its details, a followed series, a check, and a search.
    series = trial.wait_for("a rated series on the first page", lambda element: "★" in element.words, seconds=120)
    trial.tap(series)
    cover = trial.wait_for("the page of a series", lambda element: element.description.startswith("Cover for "))
    title = cover.description.removeprefix("Cover for ")
    print(f"The series is {title}", flush=True)
    trial.tap(trial.scroll_to("Follow"))
    if int(trial.shell("getprop ro.build.version.sdk")) >= 33:
        trial.tap_words("Allow")
        time.sleep(2)
    trial.shell("input keyevent KEYCODE_BACK")
    trial.wait_for_words("Trending this month")
    trial.tap_words("Following")
    trial.wait_for_words(title)
    trial.wait_for("the first check for chapters", lambda element: element.text.startswith("Last checked"), seconds=120)
    trial.picture("old-following")
    trial.tap_words("Search")
    trial.tap_words("Search MangaUpdates")
    trial.shell("input text yotsuba")
    trial.shell("input keyevent KEYCODE_ENTER")
    trial.wait_for("results of a search", lambda element: "yotsuba" in element.text.lower() and element.text != "yotsuba")
    trial.picture("old-search")

    print(trial.adb("install", "-r", new).decode(errors="replace").strip(), flush=True)
    print(f"Installed: {version(trial)}", flush=True)

    # Without a connection first, so everything on the screen comes from the old database.
    trial.shell("svc wifi disable; svc data disable")
    time.sleep(5)
    trial.open()
    trial.wait_for_words("New releases")
    trial.wait_for("saved rankings without a connection", lambda element: "★" in element.words)
    trial.picture("new-discover-offline")
    trial.tap_words("Following")
    trial.wait_for_words(title)
    trial.picture("new-following-offline")
    trial.shell("svc wifi enable; svc data enable")
    time.sleep(20)
    trial.tap_words("Discover")
    trial.tap_words("New releases")
    trial.wait_for("a chapter that came out lately", lambda element: element.text.startswith("Chapter "), seconds=90)
    trial.picture("new-releases")
    trial.stop_after_crash()
    print("The update works.")


if __name__ == "__main__":
    main(*sys.argv[1:])
