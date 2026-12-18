"""Qualify a separate Perfetto input using the registered Vivo trace evidence."""

import argparse
from collections import Counter, defaultdict
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile

from analyze import HERE, PROCESSOR_HASH, number, query, read, verify_capture
from inspect_release import sha, write
from verify_run import VIVO, check_replay, require


WORK = HERE / "local/t019"
HEALTH_SQL = HERE.parent / "T-012/trace-health.sql"
ARCHIVE_SERIES = HERE / "receipts/visit-1/vivo-retry/series.json"
DAEMON = "/system/bin/lmkd"
PARSE_STAT = "systrace_parse_failure"
KILL_DETAIL = rb"Kill '[A-Za-z0-9_.:/-]+' \([0-9]+\), uid [0-9]+, "
WATERMARK_FIELDS = (
    b"nr_free_pages active_anon inactive_anon active_file inactive_file vital staple shmem unevictable "
    b"swap_cached SReclaimable SUnreclaim cma_free rscisf_pages rscibf_pages NR_ION free_ion NR_GPU "
    b"free_gpu thp_pool order3_pool gpu_total gpu_private"
)
# Full message forms reviewed against the 88 registered source chunks.
DIAGNOSTICS = {
    "memory pressure": rb"level [0-9]+ medium pressure event triggered",
    "memory level change": rb"memory level changed [0-9]+->[0-9]+ for trigger",
    "memory thrashing": rb"thrashing: [0-9]+% thrashing_limit: [0-9]+% prev_thrash_growth: [0-9]+%",
    "memory watermark": b"smallest wmark breached: high " + b" ".join(
        field + rb": [0-9]+" for field in WATERMARK_FIELDS.split()
    ),
    "low-memory kill": KILL_DETAIL + rb"oom_adj -?[0-9]+ to free [0-9]+kB",
    "compaction kill": KILL_DETAIL + (
        rb"oom_score_adj -?[0-9]+ to free [0-9]+kB rss, [0-9]+kB swap; "
        rb"reason: device is in compaction and low on memory"
    ),
}


@dataclass
class Snapshot:
    health: dict
    prints: list
    stats: Counter
    facts: dict


@dataclass
class WireField:
    number: int
    wire: int
    raw: memoryview
    value: int | memoryview


def read_varint(data, offset):
    value = 0
    for shift in range(0, 70, 7):
        require(offset < len(data), "Truncated protobuf varint")
        byte = data[offset]
        offset += 1
        require(shift != 63 or byte <= 1, "Malformed protobuf varint")
        value |= (byte & 127) << shift
        if byte < 128:
            return value, offset
    raise ValueError("Malformed protobuf varint")


def varint(value):
    encoded = bytearray()
    while value > 127:
        encoded.append((value & 127) | 128)
        value >>= 7
    encoded.append(value)
    return bytes(encoded)


def wire_fields(data):
    offset = 0
    while offset < len(data):
        start = offset
        tag, offset = read_varint(data, offset)
        field, wire = tag >> 3, tag & 7
        require(0 < field < (1 << 29) and wire in (0, 1, 2, 5), "Malformed protobuf field")
        if wire == 0:
            value, offset = read_varint(data, offset)
        else:
            if wire == 2:
                size, offset = read_varint(data, offset)
            else:
                size = 8 if wire == 1 else 4
            require(offset + size <= len(data), "Truncated protobuf field")
            value = data[offset:offset + size]
            offset += size
        yield WireField(field, wire, data[start:offset], value)


def field_value(fields, tag, wire, *, optional=False):
    entries = [field for field in fields if field.number == tag]
    if not entries and optional:
        return None
    require(len(entries) == 1 and entries[0].wire == wire, f"Malformed protobuf field {tag}")
    return entries[0].value


def length_field(tag, payload):
    return varint(tag << 3 | 2) + varint(len(payload)) + payload


def rewrite_trace(data, omissions):
    """Retain original field bytes except omitted events and enclosing lengths."""
    keys = {(int(row["ts"]), int(row["tid"]), bytes.fromhex(row["message_hex"])): row for row in omissions}
    timestamps = {(ts, tid) for ts, tid, _ in keys}
    found, coincident = Counter(), Counter()
    rewritten = bytearray() if omissions else None
    packets = 0
    for packet in wire_fields(memoryview(data)):
        if packet.number != 1:  # Trace.packet
            if rewritten is not None:
                rewritten.extend(packet.raw)
            continue
        packets += 1
        require(packet.wire == 2, "Malformed Trace.packet")
        packet_fields = list(wire_fields(packet.value))
        if omissions:
            require(not any(field.number in (50, 133) for field in packet_fields),
                    "A compressed packet prevents unique print attribution")
        bundle_data = field_value(packet_fields, 1, 2, optional=True)  # TracePacket.ftrace_events
        replacement = None
        if bundle_data is not None:
            bundle = list(wire_fields(bundle_data))
            cpu = field_value(bundle, 1, 0, optional=True)
            clock = field_value(bundle, 5, 0, optional=True)
            dropped = set()
            for index, event in enumerate(bundle):
                if event.number != 2:  # FtraceEventBundle.event
                    continue
                require(event.wire == 2, "Malformed FtraceEventBundle.event")
                event_fields = list(wire_fields(event.value))
                printed = field_value(event_fields, 3, 2, optional=True)  # FtraceEvent.print
                if printed is None:
                    continue
                ts = field_value(event_fields, 1, 0)
                tid = field_value(event_fields, 2, 0)
                buf = field_value(list(wire_fields(printed)), 2, 2)
                if (ts, tid) not in timestamps:
                    continue
                coincident[ts, tid] += 1
                key = ts, tid, bytes(buf)
                if key not in keys:
                    continue
                require(clock in (None, 0) and cpu == int(keys[key]["cpu"]),
                        "Print clock or CPU does not match its attribution")
                require(all(field.number in (1, 2, 3, 5) for field in event_fields),
                        "Print event includes other payload fields")
                found[key] += 1
                dropped.add(index)
            if dropped:
                payload = b"".join(event.raw for index, event in enumerate(bundle) if index not in dropped)
                replacement = length_field(1, payload)
        if rewritten is not None:
            if replacement is None:
                rewritten.extend(packet.raw)
            else:
                payload = b"".join(replacement if field.number == 1 else field.raw for field in packet_fields)
                rewritten.extend(length_field(1, payload))
    require(packets > 0, "No Trace.packet found")
    require(all(count == 1 for count in coincident.values()), "Ambiguous packet print timestamp and TID")
    require(found == Counter(keys.keys()), "Packet prints did not match exact attributed timestamps, TIDs and bytes")
    return data if rewritten is None else rewritten


def comparable_value(key, value):
    if key in ("upload_candidates_hex", "swap_candidates_hex") and value not in ("[NULL]", ""):
        intervals = json.loads(bytes.fromhex(value))
        return tuple(sorted(json.dumps(interval, sort_keys=True) for interval in intervals))
    return value


def renderer_facts(rows, anchors):
    facts = Counter()
    for row in rows:
        stable = []
        for key, value in row.items():
            if key in ("id", "parent_id", "draw_id", "frame_scope_id"):
                value = None if number(row, key) is None else anchors[int(value)]
            elif key == "upid":
                # The associated slice anchors and pid identify the process.
                continue
            else:
                value = comparable_value(key, value)
            stable.append((key, value))
        facts[tuple(stable)] += 1
    return facts


def snapshot(processor, trace, output):
    output.mkdir()
    raw = query(processor, trace, HERE / "trace_import.sql", output / "provenance.csv")
    frames = query(processor, trace, HERE / "frames.sql", output / "frames.csv")
    events = query(processor, trace, HERE / "events.sql", output / "events.csv")
    health = query(processor, trace, HEALTH_SQL, output / "health.csv")
    require(len(health) == 1, "Missing trace health result")
    facts = defaultdict(Counter)
    prints, stats, anchors, parents = [], Counter(), {}, {}
    for row in raw:
        section, payload = row["section"], bytes.fromhex(row["payload"]).decode("utf-8")
        if section == "prints":
            prints.append(json.loads(payload))
        elif section == "stats":
            stats[tuple("[NULL]" if item is None else str(item) for item in json.loads(payload))] += 1
        elif section == "slice_anchor":
            identity, parent, *stable = json.loads(payload)
            anchors[identity] = tuple(stable)
            parents[identity] = parent
        else:
            facts[section][payload] += 1
    for identity, parent in parents.items():
        facts["slice_ancestry"][anchors[identity], None if parent is None else anchors[parent]] += 1
    facts["frames"] = renderer_facts(frames, anchors)
    facts["events"] = renderer_facts(events, anchors)
    return Snapshot(health[0], prints, stats, dict(facts))


def marker(message):
    # Recognize the supported Systrace phases and clock sync records. The
    # processor's parse count still controls whether the chunk is admissible.
    message = message.rstrip(b"\n\0")
    return (message == b"E" or message.startswith(b"trace_event_clock_sync:")
            or re.fullmatch(rb"(?:[BECSFINHGJKTW]\|[0-9]+)(?:\|[^\0\n]*)?", message) is not None)


def original_omissions(before):
    omissions = []
    for row in before.prints:
        if row["process"] != DAEMON:
            continue
        message = bytes.fromhex(row["message_hex"])
        if marker(message):
            continue
        reason = next((name for name, pattern in DIAGNOSTICS.items()
                       if re.fullmatch(pattern, message.rstrip(b"\n"))), None)
        require(reason is not None, "Unknown lmkd print format")
        require(row["ts"] is not None and row["tid"] is not None and row["pid"] is not None
                and row["cpu"] is not None and int(row["reused"]) == 0, "Ambiguous lmkd print attribution")
        omissions.append(dict(row, reason=reason))
    require(len({(row["ts"], row["tid"]) for row in omissions}) == len(omissions),
            "Ambiguous attributed print timestamp and TID")
    require(int(before.health["parse_errors"]) == len(omissions),
            "Systrace failures do not balance the attributed prints")
    return omissions


def require_equivalent(before, after, omissions):
    for section in sorted(before.facts.keys() | after.facts.keys()):
        require(before.facts.get(section) == after.facts.get(section), f"Trace evidence changed: {section}")
    require(Counter(stat for stat in before.stats.elements() if stat[0] != PARSE_STAT) == after.stats,
            "Other importer or loss diagnostics changed")
    expected = Counter(tuple(sorted(row.items())) for row in before.prints)
    for row in omissions:
        expected[tuple(sorted((key, value) for key, value in row.items() if key != "reason"))] -= 1
    require(+expected == Counter(tuple(sorted(row.items())) for row in after.prints),
            "The remaining print evidence changed")
    require(before.health.keys() == after.health.keys() and before.health.get("section") == after.health.get("section"),
            "Health result structure changed")
    require(int(after.health["parse_errors"]) == 0, "Attributed Systrace failures did not clear")
    tallies = Counter()
    for row in omissions:
        message = bytes.fromhex(row["message_hex"])
        kill = message.startswith(b"Kill ")
        companion = message.startswith(b"Kill 'com.acp.snakemath.test'")
        during_play = int(row.get("during_play", 0))
        tallies["lmkd_prints"] += kill
        tallies["companion_process_prints"] += companion
        tallies["prints_during_play"] += kill and during_play
        tallies["companion_prints_during_play"] += companion and during_play
    for key in before.health.keys() - {"parse_errors", "section"}:
        require(int(before.health[key]) - tallies[key] == int(after.health[key]), f"Health evidence changed: {key}")


def hash_bytes(data):
    return hashlib.sha256(data).hexdigest()


def qualify_chunk(processor: Path, source: Path, expected_sha256: str, output_dir: Path) -> Path:
    require(sha(processor) == PROCESSOR_HASH, "Trace processor identity changed")
    data = source.read_bytes()
    require(hash_bytes(data) == expected_sha256, f"Source trace hash differs: {source}")
    output_dir.mkdir(parents=True, exist_ok=True)
    accepted = output_dir / "accepted"
    require(not accepted.exists(), f"Qualification output already exists: {accepted}")
    with tempfile.TemporaryDirectory(prefix="proof-", dir=output_dir) as temporary:
        scratch = Path(temporary)
        before = snapshot(processor, source, scratch / "raw")
        omissions = original_omissions(before)
        result = rewrite_trace(data, omissions)
        publication = scratch / "publish"
        publication.mkdir()
        candidate = publication / "import.pftrace"
        after = before
        if omissions:
            candidate.write_bytes(result)
            after = snapshot(processor, candidate, scratch / "derived")
            require_equivalent(before, after, omissions)
        derived_hash = hash_bytes(result)
        require(sha(source) == expected_sha256 and sha(processor) == PROCESSOR_HASH,
                f"Source trace or trace processor changed during qualification: {source}")
        require(not omissions or sha(candidate) == derived_hash, "Staged import copy changed")
        write(publication / "audit.json", dict(
            source=source.as_posix(), originalSha256=expected_sha256, derivedSha256=derived_hash,
            processorSha256=PROCESSOR_HASH, rawHealth=before.health, derivedHealth=after.health,
            rawPrintCount=len(before.prints), derivedPrintCount=len(after.prints),
            counts={key: sum(value.values()) for key, value in before.facts.items()},
            omissions=[dict(source=DAEMON, ts=int(row["ts"]), tid=int(row["tid"]), cpu=int(row["cpu"]),
                            messageSha256=hash_bytes(bytes.fromhex(row["message_hex"])), reason=row["reason"])
                       for row in omissions],
        ))
        os.rename(publication, accepted)
    return accepted / "import.pftrace" if omissions else source


def pinned_processor():
    processor = Path(os.getenv("SM_TRACE_PROCESSOR", HERE.parent / "T-014/local/trace_processor_shell.exe"))
    require(sha(processor) == PROCESSOR_HASH, "Trace processor identity changed")
    return processor


def archive_inputs(pair):
    from samsung import diagnostic_rows

    series = read(ARCHIVE_SERIES)
    runs = series["runs"]
    require(series["visit"] == 1 and series["model"] == VIVO.model
            and series["appSha256"] == pair["debug"]["sha256"]
            and series["companionSha256"] == pair["companion"]["sha256"]
            and len(runs) == 8 and runs == diagnostic_rows(runs[0]["runId"].rsplit("-", 1)[0], VIVO),
            "Changed archived Vivo series")
    inputs = []
    for row in runs:
        folder = HERE / "local" / row["runId"]
        archived = HERE / "receipts" / row["runId"]
        for name in ("attempt.json", "manifest.json", "result.json", "ready.json", "instrument.log", "device-context.json"):
            require((archived / name).is_file() and sha(folder / name) == sha(archived / name),
                    f"Archived receipt changed: {row['runId']}/{name}")
        attempt = verify_capture(folder, pair, row)
        receipt = read(folder / "result.json")
        check_replay(attempt, receipt)
        if row["slot"] == 4:
            require(receipt["commits"] < 224, "Archived first two-axis run changed coverage")
            commits = receipt["commits"]
        for chunk in attempt["chunks"]:
            inputs.append((row["runId"], chunk["directory"], chunk["sha256"]))
    require(len(inputs) == 88, "Expected all 88 archived Vivo chunks")
    return inputs, commits


def receipt_hashes():
    receipts = HERE / "receipts"
    return {path.relative_to(receipts).as_posix(): sha(path) for path in sorted(receipts.rglob("*")) if path.is_file()}


def qualify_registered(processor, output, source_row):
    run_id, chunk, expected = source_row
    source = HERE / "local" / run_id / chunk / "capture.pftrace"
    directory = output / run_id / chunk
    try:
        result = qualify_chunk(processor, source, expected, directory)
        audit = read(directory / "accepted/audit.json")
        require(sha(result) == audit["derivedSha256"], "Qualified trace hash changed")
    except (OSError, ValueError, RuntimeError, KeyError, subprocess.SubprocessError) as error:
        raise ValueError(f"{run_id}/{chunk}: {error}") from error
    return dict(runId=run_id, chunk=chunk, status="copy" if result != source else "original",
                originalSha256=expected, derivedSha256=audit["derivedSha256"], removed=len(audit["omissions"]),
                rawHealth=audit["rawHealth"], derivedHealth=audit["derivedHealth"])


def archive_totals(rows):
    copies = sum(row["status"] == "copy" and row["removed"] > 0
                 and row["originalSha256"] != row["derivedSha256"] for row in rows)
    clean = sum(row["status"] == "original" and row["removed"] == 0
                and row["originalSha256"] == row["derivedSha256"] for row in rows)
    removed = sum(row["removed"] for row in rows)
    require((len(rows), copies, clean, removed) == (88, 29, 59, 859),
            f"Archive proof expected 29 affected and 59 clean chunks and 859 omissions; got {copies}, {clean}, {removed}")
    return dict(inputs=len(rows), affectedChunks=copies, cleanChunks=clean, attributedFailures=removed)


def qualify_archive(output_dir):
    from samsung import qualified

    processor = pinned_processor()
    pair = qualified(1)
    original_receipts = receipt_hashes()
    series_hash = sha(ARCHIVE_SERIES)
    inputs, commits = archive_inputs(pair)
    output_dir.parent.mkdir(parents=True, exist_ok=True)
    require(not output_dir.exists(), f"Archive output already exists: {output_dir}")
    with tempfile.TemporaryDirectory(prefix="archive-", dir=output_dir.parent) as temporary:
        stage = Path(temporary) / "publish"
        stage.mkdir()
        with ThreadPoolExecutor(max_workers=4) as executor:
            futures = [executor.submit(qualify_registered, processor, stage, item) for item in inputs]
            try:
                rows = [future.result() for future in futures]
            finally:
                for future in futures:
                    future.cancel()
        totals = archive_totals(rows)
        require(archive_inputs(pair) == (inputs, commits) and receipt_hashes() == original_receipts
                and sha(ARCHIVE_SERIES) == series_hash and pinned_processor() == processor,
                "Original trace, fixture, processor or receipt changed during qualification")
        report = dict(status="passed", processorSha256=PROCESSOR_HASH, seriesSha256=series_hash,
                      appSha256=pair["debug"]["sha256"], companionSha256=pair["companion"]["sha256"],
                      firstWrapXYCommits=commits, receiptsUnchanged=True, **totals, chunks=rows)
        write(stage / "archive-import.json", report)
        os.rename(stage, output_dir)
    return report


def require_archive_pass(pair):
    processor = pinned_processor()
    report_path = WORK / "archive/archive-import.json"
    require(report_path.is_file(), "Passing T-019 offline archive qualification is required")
    report = read(report_path)
    require(report["status"] == "passed" and report["processorSha256"] == sha(processor)
            and report["seriesSha256"] == sha(ARCHIVE_SERIES)
            and report["appSha256"] == pair["debug"]["sha256"]
            and report["companionSha256"] == pair["companion"]["sha256"]
            and report["receiptsUnchanged"] is True,
            "Offline archive pass does not match the registered series, APKs and processor")
    inputs, commits = archive_inputs(pair)
    rows = report["chunks"]
    require(report["firstWrapXYCommits"] == commits
            and [(row["runId"], row["chunk"], row["originalSha256"]) for row in rows] == inputs
            and all(report[key] == value for key, value in archive_totals(rows).items()),
            "Offline pass does not account for the registered captures")
    for row in rows:
        stored = report_path.parent / row["runId"] / row["chunk"] / "accepted"
        audit = read(stored / "audit.json")
        require(audit["processorSha256"] == PROCESSOR_HASH and len(audit["omissions"]) == row["removed"]
                and all(audit[key] == row[key] for key in ("originalSha256", "derivedSha256",
                                                          "rawHealth", "derivedHealth"))
                and int(row["rawHealth"]["parse_errors"]) == row["removed"]
                and int(row["derivedHealth"]["parse_errors"]) == 0
                and (row["status"] == "original" or sha(stored / "import.pftrace") == row["derivedSha256"]),
                f"Archive proof is stale for {row['runId']}/{row['chunk']}")
    return sha(report_path)


def restored_probe_issues(ledger):
    from capture import sixty_hz
    from samsung import PACKAGES, PROBE_LIMIT_SECONDS, PROBE_SLOT_SECONDS

    require(ledger["segmentStarted"] is None and not ledger.get("restorationPending")
            and ledger["events"][-1].get("restorationVerified") is True,
            "Restore the Vivo before running probe analysis")
    issues = []
    restored = [event for event in ledger["events"] if event["action"] == "restored"]
    expected_packages = {kind: ledger.get("original", {}).get(kind, {}).get("sha256") for kind in PACKAGES}
    settings = ledger.get("settings", {})
    if (not restored or not all(expected_packages.values()) or restored[-1]["installed"] != expected_packages
            or set(settings) != {"peak_refresh_rate", "screen_off_timeout"} or restored[-1]["settings"] != settings):
        issues.append("Both original Vivo APK hashes and display settings lack verified restoration")
    if (ledger["totalLimitSeconds"] != PROBE_LIMIT_SECONDS or ledger["slotSeconds"] != PROBE_SLOT_SECONDS
            or ledger["activeSeconds"] > PROBE_LIMIT_SECONDS or ledger["reserveSeconds"] < 180):
        issues.append("Visit exceeded its approved time or restoration bounds")
    setup = next((event["context"] for event in ledger["events"] if event["action"] == "setup verified"), {})
    original_context = next((event["context"] for event in ledger["events"]
                             if event["action"] == "restoration path verified"), {})
    if not (VIVO.is_awake(original_context.get("power", "")) and VIVO.is_awake(setup.get("power", ""))
            and sixty_hz(setup.get("modes", []))):
        issues.append("Awake Vivo setup and 60 Hz are unverified")
    phase = next((event["at"] for event in ledger["events"] if event["action"] == "board phase check passed"), None)
    if phase is None:
        issues.append("The matched Vivo phase check did not pass")
    cutoff = PROBE_LIMIT_SECONDS - ledger["reserveSeconds"]
    arms = [event for event in ledger["events"] if event["action"] == "capture"]
    arm_identity = [(event["slot"], event["runId"]) for event in arms]
    ids = [(row["slot"], row["runId"]) for row in ledger["slots"]]
    if arm_identity != ids[:len(arms)] or [run for _, run in arm_identity] != ledger.get("armedRuns", []):
        issues.append("The armed Vivo slots differ from the registered order")
    if any(phase is None or not phase <= event["at"] <= cutoff - (len(ids) - index) * PROBE_SLOT_SECONDS
           for index, event in enumerate(arms)):
        issues.append("The ledger does not prove the 66-second admission margin for each remaining slot")
    finishes = [event for event in ledger["events"] if event["action"] == "capture result" and event.get("passed")]
    arm_times = {(event["slot"], event["runId"]): event["at"] for event in arms}
    finish_ids = [(event["slot"], event["runId"]) for event in finishes]
    if finish_ids != arm_identity[:len(finishes)] or any(
        not arm_times.get(key, float("inf")) <= event["at"] <= min(cutoff, ledger["activeSeconds"])
        for key, event in zip(finish_ids, finishes)
    ):
        issues.append("The ledger does not prove successful capture results before the capture cutoff")
    return issues


def analyze_probe_run(processor, output, pair, row):
    from analyze import analyze_run

    run = row["runId"]
    folder = HERE / "local" / run
    attempt = verify_capture(folder, pair, row)
    fixture = read(folder / "result.json")
    check_replay(attempt, fixture)
    proofs = [qualify_registered(processor, output / "imports", (run, chunk["directory"], chunk["sha256"]))
              for chunk in attempt["chunks"]]
    paths = [folder / proof["chunk"] / "capture.pftrace" if proof["status"] == "original" else
             output / "imports" / run / proof["chunk"] / "accepted/import.pftrace" for proof in proofs]
    presentations = []
    destination = output / run
    metrics = analyze_run(folder, pair, row, trace_paths=paths, output_dir=destination,
                          presentation_audit=presentations)
    write(destination / "presentations.json", presentations)
    issues = []
    if fixture["commits"] < 96:
        issues.append("Fewer than 96 engine-checked replay moves")
    if metrics["operations"]["missing"]:
        issues.append("Eligible draws lack verified operation counts")
    if not presentations:
        issues.append("No usable joined app/display presentation at a verified replay position")
    return dict(runId=run, route=row["replayRoute"], status="passed" if not issues else "partial", issues=issues,
                checkedMoves=fixture["commits"], checkedLaps=fixture["commits"] // 96,
                usablePresentations=len(presentations), verifiedPresentationPositions=len({p["position"] for p in presentations}),
                firstUsablePresentation=presentations[0] if presentations else None,
                eligibleNs=metrics["selectedNs"], phaseExposureNs=metrics["phaseExposureNs"],
                copyCounts=metrics["copyCounts"], operations=metrics["operations"], chunks=proofs,
                affectedChunks=sum(proof["status"] == "copy" for proof in proofs))


def qualify_probe(output_dir):
    from samsung import probe_rows, qualified

    processor = pinned_processor()
    pair = qualified(1)
    archive_hash = require_archive_pass(pair)
    series_file = WORK / "probe-series.json"
    series = read(series_file)
    ledger = read(WORK / "vivo-probe-ledger.json")["visits"]["1"]
    rows = series["runs"]
    require(series["visit"] == 1 and series["model"] == VIVO.model and len(rows) == 2
            and rows == probe_rows(rows[0]["runId"].rsplit("-", 1)[0]) == ledger["slots"]
            and series["archiveSha256"] == ledger["archiveSha256"] == archive_hash
            and series["appSha256"] == pair["debug"]["sha256"]
            and series["companionSha256"] == pair["companion"]["sha256"]
            and ledger["seriesSha256"] == sha(series_file), "Registered Vivo probe or APK identities changed")
    issues = restored_probe_issues(ledger)
    output_dir.mkdir(parents=True, exist_ok=False)
    outcomes = []
    completed = {event["runId"] for event in ledger["events"]
                 if event["action"] == "capture result" and event.get("passed") is True}
    for row in rows:
        run = row["runId"]
        try:
            require(run in ledger.get("armedRuns", []) and run in completed, "Registered slot did not complete")
            outcomes.append(analyze_probe_run(processor, output_dir, pair, row))
        except (OSError, ValueError, RuntimeError, KeyError, subprocess.SubprocessError) as error:
            outcomes.append(dict(runId=run, route=row["replayRoute"], status="partial", issues=[str(error)]))
    passed = not issues and all(outcome["status"] == "passed" for outcome in outcomes)
    affected = sum(outcome.get("affectedChunks", 0) for outcome in outcomes)
    report = dict(status="passed" if passed else "partial", issues=issues, archiveSha256=archive_hash,
                  processorSha256=PROCESSOR_HASH, activeSeconds=ledger["activeSeconds"],
                  restorationReserveSeconds=ledger["reserveSeconds"], affectedChunks=affected,
                  freshImportCoverage=("affected input exercised" if affected else
                                       "clean fresh collection; affected-input recovery exercised in archive" if passed else
                                       "no affected fresh input verified"),
                  outcomes=outcomes)
    write(output_dir / "probe-summary.json", report)
    return report


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("archive", "probe"))
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    if args.command == "archive":
        report = qualify_archive(args.out)
        print(f"Archive passed: {report['inputs']} inputs, {report['attributedFailures']} attributed failures, "
              f"{report['cleanChunks']} clean originals")
    else:
        report = qualify_probe(args.out)
        print(f"Vivo probe {report['status']}; see {args.out / 'probe-summary.json'}")
        raise SystemExit(report["status"] != "passed")
