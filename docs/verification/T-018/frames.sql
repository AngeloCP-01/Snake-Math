-- Derived from T-012 compare.sql. Use --full-sort for complete frame ancestry.
CREATE PERFETTO TABLE t015_app_processes AS
SELECT upid FROM process WHERE name = 'com.acp.snakemath'
UNION
-- The initial chunk can identify the launched process as zygote64 before the rename arrives.
SELECT DISTINCT t.upid
FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
JOIN process p USING (upid)
WHERE t.tid = p.pid AND s.name GLOB 'SM.renderer.identity run=* mode=*'
  AND EXISTS (SELECT 1 FROM actual_frame_timeline_slice f WHERE f.upid = t.upid
              AND f.layer_name GLOB '*com.acp.snakemath*MainActivity*');

CREATE PERFETTO TABLE t014_threads AS
SELECT t.utid, t.upid, p.pid, t.tid = p.pid AS is_main, t.name
FROM thread t JOIN process p USING (upid) JOIN t015_app_processes USING (upid);

CREATE PERFETTO TABLE t014_slices AS
SELECT s.*, t.upid, t.utid, t.pid, t.is_main, t.name AS thread_name
FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN t014_threads t USING (utid);

CREATE PERFETTO TABLE t014_identity AS
SELECT parent_id, name FROM t014_slices WHERE name GLOB 'SM.renderer.identity *';

CREATE PERFETTO TABLE t014_static AS
SELECT upid, parent_id, dur FROM t014_slices WHERE name = 'SM.board.static';

CREATE PERFETTO TABLE t014_static_totals AS
SELECT upid, count(*) AS static_records FROM t014_static GROUP BY upid;

CREATE PERFETTO TABLE t014_moves AS
SELECT upid, ts, cast(substr(str_split(name, ' ', 1), 3) AS INT) AS session,
       cast(substr(str_split(name, ' ', 2), 3) AS INT) AS head,
       cast(substr(str_split(name, ' ', 6), 3) AS INT) AS crossing
FROM t014_slices WHERE is_main AND name GLOB 'SM.plan.facts *';

CREATE PERFETTO TABLE t014_replay AS
SELECT upid, min(CASE WHEN name GLOB 'SM.renderer.replay.start *' THEN ts END) AS active_start,
             max(CASE WHEN name GLOB 'SM.renderer.replay.end *' THEN ts END) AS active_end
FROM t014_slices WHERE is_main AND name GLOB 'SM.renderer.replay.*' GROUP BY upid;

CREATE PERFETTO TABLE t014_draws AS
WITH ranked AS (
  SELECT d.id, d.upid, d.pid, d.ts, d.parent_id AS draw_id, d.name,
         i.name AS identity, a.name AS frame_name, a.id AS frame_scope_id, a.ts + a.dur AS frame_end,
         row_number() OVER (
           PARTITION BY d.id, a.name GLOB 'Choreographer#doFrame - resynced to *'
           ORDER BY a.depth DESC, a.ts DESC, a.id DESC
         ) AS nearest
  FROM t014_slices d
  LEFT JOIN t014_identity i ON i.parent_id = d.parent_id
  LEFT JOIN ancestor_slice(d.parent_id) a ON (a.name GLOB 'Choreographer#doFrame [0-9]*'
    OR a.name GLOB 'Choreographer#doFrame - resynced to [0-9]*')
    AND a.dur > 0 AND a.ts <= d.ts AND a.ts + a.dur >= d.ts
  WHERE d.is_main AND d.name GLOB 'SM.board.pose *'
)
SELECT upid, pid, ts, id, draw_id, substr(str_split(identity, ' ', 1), 5) AS run_id,
       substr(str_split(identity, ' ', 2), 6) AS mode,
       cast(substr(str_split(name, ' ', 1), 3) AS INT) AS session,
       cast(substr(str_split(name, ' ', 2), 3) AS INT) AS head,
       cast(substr(str_split(name, ' ', 3), 3) AS INT) AS length,
       substr(str_split(name, ' ', 4), 3) AS direction,
       cast(substr(str_split(name, ' ', 5), 3) AS INT) AS turn,
       cast(substr(str_split(name, ' ', 6), 3) AS INT) AS eligible,
       cast(substr(str_split(name, ' ', 7), 3) AS INT) AS copies,
       cast(CASE WHEN frame_name GLOB 'Choreographer#doFrame - resynced to *'
                 THEN substr(frame_name, length('Choreographer#doFrame - resynced to ') + 1)
                 ELSE substr(frame_name, length('Choreographer#doFrame ') + 1) END AS INT) AS frame_token,
       frame_scope_id, frame_end, frame_name
FROM ranked WHERE nearest = 1;

CREATE PERFETTO TABLE t014_app AS
SELECT f.upid, f.surface_frame_token AS app_token, f.display_frame_token AS display_token,
       f.present_type, f.ts + f.dur AS app_end, f.jank_type,
       e.ts + e.dur AS expected_end
FROM actual_frame_timeline_slice f JOIN t015_app_processes USING (upid)
LEFT JOIN expected_frame_timeline_slice e ON e.upid = f.upid
  AND e.surface_frame_token = f.surface_frame_token AND e.layer_name = f.layer_name
WHERE f.dur > 0 AND f.layer_name GLOB '*com.acp.snakemath*MainActivity*';

CREATE PERFETTO TABLE t014_displays AS
SELECT f.display_frame_token AS display_token, f.ts + f.dur AS presented, f.dur AS sf_ns
FROM actual_frame_timeline_slice f JOIN process p USING (upid)
WHERE p.name = '/system/bin/surfaceflinger' AND f.dur > 0
  AND coalesce(f.present_type, '') NOT LIKE '%Dropped%';

CREATE PERFETTO TABLE t014_app_presentations AS
WITH presentations AS (
  SELECT DISTINCT a.upid, a.display_token, f.presented
  FROM t014_app a JOIN t014_displays f USING (display_token)
  WHERE a.present_type NOT LIKE '%Dropped%'
)
SELECT *, lag(presented) OVER (PARTITION BY upid ORDER BY presented, display_token) AS prior_app_presentation
FROM presentations;

CREATE PERFETTO TABLE t014_render AS
SELECT upid, id, utid, ts, dur,
       cast(substr(name, instr(name, ' ') + 1) AS INT) AS frame_token
FROM t014_slices WHERE thread_name = 'RenderThread' AND name GLOB 'DrawFrames [0-9]*' AND dur > 0;

CREATE PERFETTO TABLE t014_render_counts AS
SELECT upid, frame_token, count(*) AS render_associations
FROM t014_render GROUP BY upid, frame_token;

CREATE PERFETTO TABLE t014_render_wait_slices AS
SELECT id, ts, dur, name FROM t014_slices
WHERE thread_name = 'RenderThread' AND dur > 0
  AND (name = 'dequeueBuffer' OR name GLOB '*SwapBuffer*' OR name GLOB 'Texture upload(*) *');

CREATE PERFETTO TABLE t014_render_waits AS
WITH associated AS (
  SELECT w.*, r.id AS render_id,
         row_number() OVER (PARTITION BY w.id ORDER BY a.depth DESC, a.ts DESC) AS nearest
  FROM t014_render_wait_slices w JOIN ancestor_slice(w.id) a
  JOIN t014_render r ON r.id = a.id
)
SELECT * FROM associated WHERE nearest = 1;

CREATE PERFETTO TABLE t014_render_details AS
WITH waits AS (
  SELECT render_id, sum(CASE WHEN name = 'dequeueBuffer' THEN dur END) AS dequeue_ns,
         max(CASE WHEN name GLOB '*SwapBuffer*' THEN dur END) AS swap_ns
  FROM t014_render_waits GROUP BY render_id
), swaps AS (
  SELECT render_id, hex(json_group_array(json_object('ts', ts, 'duration', dur))) AS swap_candidates_hex
  FROM t014_render_waits WHERE name GLOB '*SwapBuffer*' GROUP BY render_id
), upload_slices AS (
  SELECT u.*, CASE WHEN u.dur > 250000000 THEN (
           SELECT sum(min(st.ts + st.dur, u.ts + u.dur) - max(st.ts, u.ts))
           FROM thread_state st WHERE st.utid = r.utid AND st.state GLOB 'S*'
             AND st.dur > 0 AND st.ts < u.ts + u.dur AND st.ts + st.dur > u.ts
         ) END AS sleep_ns
  FROM t014_render_waits u JOIN t014_render r ON r.id = u.render_id
  WHERE u.name GLOB 'Texture upload(*) *'
), uploads AS (
  SELECT render_id, hex(json_group_array(json_object(
    'ts', ts, 'duration', dur, 'name', name, 'sleep', sleep_ns
  ))) AS upload_candidates_hex
  FROM upload_slices GROUP BY render_id
)
SELECT r.*, u.upload_candidates_hex, w.dequeue_ns, w.swap_ns, swaps.swap_candidates_hex
FROM t014_render r LEFT JOIN waits w ON w.render_id = r.id
LEFT JOIN swaps ON swaps.render_id = r.id
LEFT JOIN uploads u ON u.render_id = r.id;

WITH annotated AS (
  SELECT d.*, (SELECT m.crossing FROM t014_moves m WHERE m.upid = d.upid
                        AND m.session = d.session AND m.head = d.head AND m.ts <= d.ts
                        ORDER BY m.ts DESC LIMIT 1) AS crossing,
         (SELECT max(r.dur) FROM ancestor_slice(d.draw_id) r
           WHERE r.name GLOB 'Record View#draw*' AND r.dur > 0) AS record_ns,
         (SELECT max(s.dur) FROM t014_static s WHERE s.parent_id = d.draw_id) AS draw_static_ns,
         (SELECT max(w.dur) FROM descendant_slice(d.frame_scope_id) w
           WHERE w.name = 'postAndWait' AND w.dur > 0 AND w.ts >= d.ts
             AND w.ts + w.dur <= d.frame_end) AS post_wait_ns,
         coalesce(rc.render_associations, 0) AS render_associations
  FROM t014_draws d LEFT JOIN t014_render_counts rc USING (upid, frame_token)
)
SELECT d.*, board.ts AS draw_start, board.dur AS draw_duration,
       CASE WHEN board.dur >= 0 THEN board.ts + board.dur ELSE NULL END AS draw_end,
       (SELECT max(w.dur) FROM t014_slices w
        WHERE w.parent_id = board.id AND w.name = 'SM.board.prepare' AND w.dur >= 0) AS prepare_ns,
       a.app_token, a.display_token, a.present_type, a.jank_type, a.app_end, a.expected_end,
       f.presented, f.sf_ns, order_info.prior_app_presentation,
       r.upload_candidates_hex,
       r.dequeue_ns, r.swap_ns, r.swap_candidates_hex, replay.active_start, replay.active_end,
       (SELECT start_ts FROM trace_bounds) AS trace_start, (SELECT end_ts FROM trace_bounds) AS trace_end,
       (SELECT count(*) > 0 AND count(*) = sum(ts = clock_value)
        FROM clock_snapshot WHERE clock_id = 6 AND machine_id = 0) AS boottime_verified,
       (SELECT count(*) FROM stats WHERE severity = 'data_loss' AND value > 0) AS health_loss,
       (SELECT count(*) FROM stats WHERE value > 0 AND severity = 'error' AND name IN (
          'frame_timeline_event_parser_errors',
          'frame_timeline_unpaired_end_event', 'ftrace_bundle_tokenizer_errors',
          'sorter_push_event_out_of_order'
        )) AS frame_import_errors,
       (SELECT coalesce(sum(value), 0) FROM stats WHERE severity = 'info' AND name IN (
          'frame_timeline_event_parser_errors', 'frame_timeline_unpaired_end_event'
        )) AS frame_import_notices,
       (SELECT coalesce(sum(value), 0) FROM stats WHERE name = 'slice_max_depth_exceeded') AS depth_errors,
       (SELECT min(ts) FROM slice WHERE depth >= 511) AS depth_limit_ts,
       coalesce(st.static_records, 0) AS static_records
FROM annotated d
LEFT JOIN t014_slices board ON board.id = d.draw_id AND board.name = 'SM.board.draw'
LEFT JOIN t014_app a ON a.upid = d.upid AND a.app_token = d.frame_token
LEFT JOIN t014_displays f ON f.display_token = a.display_token AND f.presented >= d.ts
  AND a.present_type NOT LIKE '%Dropped%'
LEFT JOIN t014_app_presentations order_info ON order_info.upid = d.upid
  AND order_info.display_token = f.display_token AND order_info.presented = f.presented
LEFT JOIN t014_render_details r ON r.upid = d.upid AND r.frame_token = d.frame_token
  AND d.render_associations = 1
LEFT JOIN t014_replay replay ON replay.upid = d.upid
LEFT JOIN t014_static_totals st ON st.upid = d.upid
ORDER BY d.ts, d.id, a.display_token, f.presented;
