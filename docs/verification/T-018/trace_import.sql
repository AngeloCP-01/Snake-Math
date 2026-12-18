-- Perfetto v59.1. Only the slice_anchor section exposes row IDs so the
-- caller can resolve references to stable slice identities before comparison.
CREATE PERFETTO TABLE t019_threads AS
SELECT t.utid, p.upid, t.tid, p.pid, t.name AS thread_name, p.name AS process,
       t.start_ts AS thread_birth, t.end_ts AS thread_end,
       p.start_ts AS process_birth, p.end_ts AS process_end,
       t.machine_id, t.is_idle
FROM thread t LEFT JOIN process p USING (upid);
CREATE PERFETTO INDEX t019_thread_lookup ON t019_threads(utid);

CREATE PERFETTO TABLE t019_reused_tids AS
SELECT tid FROM thread GROUP BY tid HAVING count(*) > 1;
CREATE PERFETTO TABLE t019_reused_pids AS
SELECT pid FROM process GROUP BY pid HAVING count(*) > 1;

CREATE PERFETTO TABLE t019_play_windows AS
WITH fixture AS (
  SELECT s.ts, s.name, parent.name AS event
  FROM slice s JOIN slice parent ON parent.id = s.parent_id
  WHERE s.name GLOB 'SM.fixture.key *'
), setup AS (
  SELECT ts, str_split(name, ' ', 4) AS session FROM fixture WHERE event = 'SM.fixture.setup'
), finish AS (
  SELECT ts, str_split(name, ' ', 4) AS session FROM fixture WHERE event = 'SM.fixture.after'
)
SELECT setup.ts AS start_ts, finish.ts AS end_ts FROM setup JOIN finish USING (session);

CREATE PERFETTO TABLE t019_prints AS
SELECT e.ts, e.cpu, t.tid, t.pid, t.thread_name, t.process,
       t.thread_birth, t.thread_end, t.process_birth, t.process_end,
       hex(EXTRACT_ARG(e.arg_set_id, 'buf')) AS message_hex,
       t.tid IN (SELECT tid FROM t019_reused_tids) OR t.pid IN (SELECT pid FROM t019_reused_pids) AS reused,
       EXISTS(SELECT 1 FROM t019_play_windows WHERE e.ts BETWEEN start_ts AND end_ts)
         AS during_play
FROM ftrace_event e
LEFT JOIN t019_threads t USING (utid)
WHERE e.name = 'print';

CREATE PERFETTO TABLE t019_anchors AS
SELECT s.id, s.parent_id, s.ts, s.dur, s.name, s.category, s.depth, t.tid, t.pid, t.thread_name,
       t.process, t.thread_birth, t.process_birth, s.thread_ts, s.thread_dur
FROM slice s JOIN thread_track tt ON tt.id = s.track_id
JOIN t019_threads t USING (utid)
WHERE t.process = 'com.acp.snakemath' OR t.upid IN (
  SELECT DISTINCT thread.upid
  FROM slice s JOIN thread_track t ON t.id = s.track_id JOIN thread USING (utid)
  WHERE s.name GLOB 'SM.renderer.identity run=* mode=*'
);

SELECT section, hex(payload) AS payload FROM (
SELECT 'prints' AS section, json_object('ts', ts, 'cpu', cpu, 'tid', tid, 'pid', pid,
       'thread_name', thread_name, 'process', process, 'thread_birth', thread_birth, 'thread_end', thread_end,
       'process_birth', process_birth, 'process_end', process_end, 'message_hex', message_hex,
       'reused', reused, 'during_play', during_play) AS payload
FROM t019_prints
UNION ALL
SELECT 'stats', json_array(name, idx, severity, source, machine_id, trace_id, value)
FROM stats
WHERE value != 0 AND (severity IN ('error', 'data_loss') OR name GLOB 'frame_timeline*')
UNION ALL
SELECT 'trace_bounds', json_array(start_ts, end_ts) FROM trace_bounds
UNION ALL
SELECT 'depth_boundary', json_array(min(ts)) FROM slice WHERE depth >= 511
UNION ALL
SELECT 'clocks', json_array(ts, clock_id, clock_name, clock_value, machine_id)
FROM clock_snapshot
UNION ALL
SELECT 'slice_anchor', json_array(id, parent_id, ts, dur, name, category, depth, tid, pid, thread_name,
                                 process, thread_birth, process_birth, thread_ts, thread_dur)
FROM t019_anchors
UNION ALL
SELECT 'actual_frame_timeline', json_array(f.ts, f.dur, f.category, f.name, f.depth,
    p.pid, p.name, p.start_ts, p.machine_id, f.display_frame_token, f.surface_frame_token, f.layer_name,
    f.present_type, f.on_time_finish, f.gpu_composition, f.jank_type, f.jank_severity_type, f.prediction_type,
    f.jank_tag, f.jank_tag_experimental, f.jank_score, f.latched_unsignaled_count,
    f.addressable_unsignaled_latch_count, f.latched_fence_state)
FROM actual_frame_timeline_slice f LEFT JOIN process p USING (upid)
UNION ALL
SELECT 'expected_frame_timeline', json_array(f.ts, f.dur, f.category, f.name, f.depth,
    p.pid, p.name, p.start_ts, p.machine_id, f.display_frame_token, f.surface_frame_token, f.layer_name)
FROM expected_frame_timeline_slice f LEFT JOIN process p USING (upid)
UNION ALL
SELECT 'sched', json_array(s.ts, s.dur, s.cpu, s.end_state, s.priority, t.tid, t.pid, t.thread_name, t.process,
    t.thread_birth, t.process_birth, t.machine_id, t.is_idle)
FROM sched s LEFT JOIN t019_threads t USING (utid)
UNION ALL
SELECT 'thread_state', json_array(s.ts, s.dur, s.cpu, s.state, s.io_wait, s.blocked_function, s.irq_context,
    t.tid, t.pid, t.thread_name, t.process, t.thread_birth, t.process_birth, t.machine_id,
    w.tid, w.pid, w.thread_name, w.process, w.thread_birth, w.process_birth, w.machine_id, wake.ts)
FROM thread_state s LEFT JOIN t019_threads t USING (utid)
LEFT JOIN t019_threads w ON w.utid = s.waker_utid
LEFT JOIN thread_state wake ON wake.id = s.waker_id
);
