"""Validate the route facts independently of the renderer and trace processor."""

from dataclasses import dataclass
import re


@dataclass(frozen=True)
class PhysicalTarget:
    key: str
    alias: str
    model: str
    cap_refresh: bool = False

    def series_key(self, retry=False):
        require(not retry or self.key == "vivo", "The fresh diagnosis was approved for Vivo")
        return f"{self.key}-retry" if retry else self.key

    def ledger_name(self, retry=False):
        return f"{self.series_key(retry)}-ledger.json"

    def evidence_folder(self, qualified_folder, retry=False):
        key = self.series_key(retry)
        return qualified_folder if key == "samsung" else qualified_folder / key

    @staticmethod
    def is_awake(power):
        return bool(re.search(r"(?m)^\s*mWakefulness=Awake\s*$", power))


SAMSUNG = PhysicalTarget("samsung", "SAMSUNG_SERIAL", "SM-A366U", cap_refresh=True)
VIVO = PhysicalTarget("vivo", "VIVO_Y04_SERIAL", "V2430")
TARGETS = {target.key: target for target in (SAMSUNG, VIVO)}
TARGETS_BY_ALIAS = {target.alias: target for target in TARGETS.values()}

PLACEMENTS = {"inside": (0, 0), "wrap_x": (6, 0), "wrap_y": (0, 8), "wrap_xy": (6, 8)}
LEGACY_LENGTHS = {"straight_down": 11, "two_axis_wrap": 32}
LAP = tuple(
    (x, y)
    for columns, low, high in [(range(2, 10), 2, 7), (range(9, 1, -1), 8, 13)]
    for x in columns
    for y in (range(high, low - 1, -1) if x % 2 == 0 else range(low, high + 1))
)
HEADINGS = {(0, -1): "UP", (1, 0): "RIGHT", (0, 1): "DOWN", (-1, 0): "LEFT"}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def position(route, lap_ordinal):
    x, y = LAP[lap_ordinal % len(LAP)]
    dx, dy = PLACEMENTS[route]
    return (x + dx) % 12, (y + dy) % 16


def heading(move):
    a = LAP[(move - 1) % len(LAP)]
    b = LAP[move % len(LAP)]
    return HEADINGS[(b[0] - a[0], b[1] - a[1])]


def check_replay(attempt, receipt):
    route = attempt.get("replayRoute", "straight_down")
    length = 32 if route in PLACEMENTS else LEGACY_LENGTHS.get(route)
    require(
        receipt is not None and length is not None
        and all(receipt.get(key) == attempt[key] for key in ("runId", "mode", "seconds"))
        and receipt.get("replayRoute", "straight_down") == route
        and receipt.get("status") == "passed" and receipt.get("tickMillis") == 240
        and receipt.get("length") == length,
        "Replay result did not verify the approved route",
    )
    if route in LEGACY_LENGTHS:
        require(bool(receipt.get("headCrossings")), "Legacy replay must cross the border")
        if route == "two_axis_wrap":
            require(
                receipt.get("commits", 0) >= 42 and receipt.get("turns", 0) >= 4
                and len(receipt.get("horizontalWraps", [])) >= 2
                and len(receipt.get("verticalWraps", [])) >= 2,
                "Dense legacy replay must turn and wrap on both axes",
            )
        return

    initial_head = receipt.get("initialHead")
    session = receipt.get("session")
    commits = receipt.get("commits")
    active = receipt.get("activeMillis")
    require(
        type(initial_head) is int and initial_head == 31
        and type(session) is int and session > 0
        and type(commits) is int and commits >= len(LAP)
        and type(active) is int and commits * 240 <= active
        and active >= attempt["seconds"] * 1000,
        "Invalid replay head, session, commit count or active time",
    )
    dx, dy = PLACEMENTS[route]
    body = [position(route, -index) for index in range(length)]
    require(
        receipt.get("start") == [f"{x},{y}" for x, y in body]
        and receipt.get("startDirection") == "UP" and receipt.get("startStatus") == "READY"
        and receipt.get("startScore") == 0 and receipt.get("apple") == f"{dx},{dy}",
        "Replay started with a different pose, heading or apple",
    )
    x_crossings, y_crossings = [], []
    turns = 0
    for move in range(1, commits + 1):
        x0, y0 = position(route, move - 1)
        x1, y1 = position(route, move)
        if abs(x1 - x0) > 1:
            x_crossings.append(initial_head + move)
        if abs(y1 - y0) > 1:
            y_crossings.append(initial_head + move)
        turns += heading(move) != heading(move - 1)
    require(
        receipt.get("horizontalWraps") == x_crossings and receipt.get("verticalWraps") == y_crossings
        and receipt.get("headCrossings") == sorted(x_crossings + y_crossings)
        and receipt.get("turns") == turns,
        "Replay crossings or turns differ from the matched course",
    )
