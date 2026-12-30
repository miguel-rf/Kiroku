#!/usr/bin/env python3
"""Tries out the finished app on an emulator, like somebody who has just installed it.

The other tests run the debug build with made-up series. Only this one starts the build
that people get, from which R8 has removed everything it takes for unused, and only this
one talks to the real MangaUpdates. It runs just for a version that has no release yet, so
it asks MangaUpdates for very little.

Usage: ci-release-check.py APP.apk FOLDER_FOR_PICTURES
"""

import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ElementTree
from pathlib import Path

APP = "com.kiroku.app"
DUMP = "/sdcard/kiroku-screen.xml"


class Element:
    """Something on the screen, as Android describes it to a screen reader."""

    def __init__(self, node):
        self.text = node.get("text", "")
        self.description = node.get("content-desc", "")
        self.left, self.top, self.right, self.bottom = map(int, re.findall(r"-?\d+", node.get("bounds", "0 0 0 0")))

    @property
    def words(self):
        return self.text or self.description

    @property
    def is_visible(self):
        return self.right > self.left and self.bottom > self.top


class Trial:
    def __init__(self, folder):
        self.folder = folder
        self.pictures = 0
        folder.mkdir(parents=True, exist_ok=True)

    def adb(self, *arguments):
        return subprocess.run(["adb", *arguments], stdout=subprocess.PIPE, timeout=120).stdout

    def shell(self, command):
        return self.adb("shell", command).decode(errors="replace").strip()

    def screen(self):
        """What is on the screen now. Empty while it moves, because Android then describes nothing."""
        self.shell(f"rm -f {DUMP}; uiautomator dump {DUMP}")
        try:
            root = ElementTree.fromstring(self.adb("exec-out", f"cat {DUMP}"))
        except ElementTree.ParseError:
            return []
        return [element for element in map(Element, root.iter("node")) if element.is_visible]

    def wait_for(self, what, matches, seconds=60):
        """Waits until something on the screen [matches], and returns the first such element."""
        end = time.monotonic() + seconds
        while True:
            elements = self.screen()
            found = next(filter(matches, elements), None)
            if found:
                print(f"ok: {what}", flush=True)
                return found
            self.stop_after_crash()
            if time.monotonic() > end:
                words = " | ".join(element.words for element in elements if element.words)
                self.fail(f"{what} did not appear within {seconds} seconds.\nOn the screen: {words}")
            time.sleep(1)

    def wait_for_words(self, words, seconds=60):
        return self.wait_for(f"“{words}”", lambda element: words in (element.text, element.description), seconds)

    def scroll_to(self, words, swipes=6):
        """Long titles push the rest of a page down, below what fits on the screen."""
        for _ in range(swipes):
            found = next((element for element in self.screen() if words in (element.text, element.description)), None)
            if found:
                return found
            self.shell("input swipe 500 1300 500 900 500")
        return self.wait_for_words(words, seconds=10)

    def tap(self, element):
        self.shell(f"input tap {(element.left + element.right) // 2} {(element.top + element.bottom) // 2}")

    def tap_words(self, words):
        self.tap(self.wait_for_words(words))

    def open(self):
        self.shell(f"am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n {APP}/.MainActivity")

    def picture(self, name):
        # Covers fade in.
        time.sleep(2)
        self.pictures += 1
        (self.folder / f"{self.pictures:02}-{name}.png").write_bytes(self.adb("exec-out", "screencap -p"))

    def stop_after_crash(self):
        crashes = self.adb("logcat", "-d", "-b", "crash").decode(errors="replace")
        if f"Process: {APP}" in crashes:
            self.fail(f"The app crashed.\n{crashes}")

    def fail(self, reason):
        self.picture("failure")
        sys.exit(f"FAILED: {reason}")

    def leave_and_let_android_close_the_app(self):
        """Android ends apps in the background when it needs memory. They have to come back as they were."""
        process = self.shell(f"pidof {APP}")
        self.shell("input keyevent KEYCODE_HOME")
        # Android saves what the app shows once it is out of sight.
        time.sleep(5)
        for command in (f"am kill {APP}", f"kill -9 {process}"):
            for _ in range(5):
                self.shell(command)
                time.sleep(1)
                if self.shell(f"pidof {APP}") != process:
                    print(f"ok: closed with “{command}”", flush=True)
                    return
            # Android 7 ignores the polite way. The other one needs more rights, which emulators give.
            self.adb("root")
            self.adb("wait-for-device")
        self.fail("The app could not be closed in the background.")


def main(apk, folder):
    trial = Trial(Path(folder))
    print(trial.adb("install", apk).decode(errors="replace").strip(), flush=True)
    if APP not in trial.shell(f"pm list packages {APP}"):
        trial.fail("The app could not be installed.")
    trial.shell("settings put system accelerometer_rotation 0")
    trial.open()

    # Rankings from MangaUpdates: network, JSON, and the first covers.
    series = trial.wait_for("a rated series on the first page", lambda element: "★" in element.words, seconds=120)
    trial.picture("discover")

    # The page of a series: the database too, because the page is only ever read from there.
    trial.tap(series)
    cover = trial.wait_for("the page of a series", lambda element: element.description.startswith("Cover for "))
    title = cover.description.removeprefix("Cover for ")
    print(f"The series is {title}", flush=True)
    trial.picture("series")

    def shows_series(element):
        # The bar takes over the title once the cover has scrolled away.
        return title in (element.text, element.description) or element.description == cover.description

    # Turned and closed by Android, the app finds its way back to the same page.
    trial.shell("settings put system user_rotation 1")
    time.sleep(3)
    trial.wait_for("the same page after turning the device", shows_series)
    trial.picture("turned")
    trial.shell("settings put system user_rotation 0")
    time.sleep(3)
    trial.leave_and_let_android_close_the_app()
    trial.open()
    trial.wait_for("the same page after Android closed the app", shows_series)
    trial.picture("reopened")

    # Following plans the check for new chapters, which runs for the first time right away.
    trial.tap(trial.scroll_to("Follow"))
    if int(trial.shell("getprop ro.build.version.sdk")) >= 33:
        trial.tap_words("Allow")
        time.sleep(2)
    trial.shell("input keyevent KEYCODE_BACK")
    trial.wait_for_words("Trending this month")

    # What came out lately. No cover comes with it, so the rows on the screen look theirs up.
    trial.tap_words("New releases")
    trial.wait_for("a chapter that came out lately", lambda element: element.text.startswith("Chapter "))
    trial.picture("new-releases")
    trial.shell("input keyevent KEYCODE_BACK")
    trial.wait_for_words("Trending this month")

    trial.tap_words("Following")
    trial.wait_for_words(title)
    trial.wait_for("the first check for chapters", lambda element: element.text.startswith("Last checked"), seconds=120)
    trial.picture("following")

    # A search, which loads its results page by page.
    trial.tap_words("Search")
    trial.tap_words("Search MangaUpdates")
    trial.shell("input text yotsuba")
    trial.shell("input keyevent KEYCODE_ENTER")
    result = trial.wait_for(
        "results of a search",
        lambda element: "yotsuba" in element.text.lower() and element.text != "yotsuba",
    )
    trial.picture("search")

    # What members wrote, from the end of the page. A trending series can be without comments, but not this one.
    trial.tap(result)
    trial.tap(trial.scroll_to("Comments", swipes=30))
    trial.wait_for("comments", lambda element: element.text.startswith("Written by members"))
    trial.picture("comments")
    trial.shell("input keyevent KEYCODE_BACK")
    trial.wait_for_words("Comments")
    trial.shell("input keyevent KEYCODE_BACK")

    # Files and texts can go missing as well when a build is shrunk.
    trial.tap_words("Settings")
    trial.wait_for_words("Account")
    trial.tap(trial.scroll_to("Licences"))
    trial.wait_for_words("GNU General Public License 3.0")
    trial.picture("licences")

    trial.stop_after_crash()
    print("The release build works.")


if __name__ == "__main__":
    main(*sys.argv[1:])
