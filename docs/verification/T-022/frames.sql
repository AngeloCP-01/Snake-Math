-- T-021 token association, retaining unmatched draws and unmatched app frames.
-- No ranking. A resync scope is an alternative, never a second presentation.
CREATE PERFETTO TABLE pacing_processes AS
SELECT upid FROM process WHERE name = 'com.acp.snakemath.pacing'
UNION
SELECT t.upid FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
WHERE s.name GLOB 'SM.t022.start run=*';

CREATE PERFETTO TABLE pacing_main AS
SELECT t.upid, s.*
FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
JOIN process p USING (upid) JOIN pacing_processes USING (upid)
WHERE t.tid = p.pid;

CREATE PERFETTO TABLE pacing_draws AS
SELECT d.upid, coalesce(p.id, d.id) AS pose_id, coalesce(p.ts, d.ts) AS draw_ts,
       p.name AS pose, d.dur AS board_ns, a.id AS scope_id, a.ts AS scope_start,
       cast(substr(a.name, CASE WHEN a.name GLOB '*resynced to *'
         THEN length('Choreographer#doFrame - resynced to ') + 1
         ELSE length('Choreographer#doFrame ') + 1 END) AS INT) AS token,
       i.id AS identity_id, i.name AS identity, w.id AS work_id, w.name AS work,
       sc.id AS scene_id, sc.name AS scene
FROM pacing_main d
LEFT JOIN ancestor_slice(d.id) a ON (a.name GLOB 'Choreographer#doFrame [0-9]*'
    OR a.name GLOB 'Choreographer#doFrame - resynced to [0-9]*')
    AND a.dur > 0 AND a.ts <= d.ts AND d.ts + d.dur <= a.ts + a.dur
LEFT JOIN pacing_main p ON p.parent_id = d.id AND p.name GLOB 'SM.board.pose *'
LEFT JOIN pacing_main i ON i.parent_id = d.id AND i.name GLOB 'SM.renderer.identity *'
LEFT JOIN pacing_main w ON w.parent_id = d.id AND w.name GLOB 'SM.mesh req=*'
LEFT JOIN pacing_main sc ON sc.parent_id = d.id AND sc.name GLOB 'SM.t022.scene *'
WHERE d.name = 'SM.board.draw';

CREATE PERFETTO TABLE pacing_apps AS
WITH deadlines AS (
  SELECT upid, surface_frame_token, layer_name, CASE WHEN count(*) = 1 THEN min(ts + dur) END AS deadline
  FROM expected_frame_timeline_slice JOIN pacing_processes USING (upid)
  WHERE dur > 0 GROUP BY upid, surface_frame_token, layer_name
)
SELECT a.upid, a.id AS app_id, a.surface_frame_token AS app_token, a.display_frame_token AS display_token,
       a.layer_name, a.ts AS app_start, CASE WHEN a.dur > 0 THEN a.ts + a.dur END AS app_end,
       a.present_type AS app_status, e.deadline
FROM actual_frame_timeline_slice a JOIN pacing_processes USING (upid)
LEFT JOIN deadlines e USING (upid, surface_frame_token, layer_name)
WHERE a.layer_name GLOB '*com.acp.snakemath.pacing*MainActivity*';

CREATE PERFETTO TABLE pacing_displays AS
SELECT f.upid AS display_upid, f.display_frame_token AS display_token, f.id AS display_id,
       CASE WHEN f.dur > 0 THEN f.ts + f.dur END AS presented, f.present_type AS display_status
FROM actual_frame_timeline_slice f JOIN process p USING (upid)
WHERE p.name = '/system/bin/surfaceflinger';

WITH candidates AS (
  SELECT a.upid, d.pose_id, d.draw_ts, d.pose, d.board_ns, d.scope_id, d.scope_start,
         d.identity_id, d.identity, d.work_id, d.work, d.scene_id, d.scene,
         a.app_id, a.app_token, a.display_token, a.layer_name, a.app_start, a.app_end, a.app_status, a.deadline
  FROM pacing_apps a LEFT JOIN pacing_draws d ON d.upid = a.upid AND d.token = a.app_token
  UNION ALL
  SELECT d.upid, d.pose_id, d.draw_ts, d.pose, d.board_ns, d.scope_id, d.scope_start,
         d.identity_id, d.identity, d.work_id, d.work, d.scene_id, d.scene,
         NULL, d.token, NULL, NULL, NULL, NULL, NULL, NULL
  FROM pacing_draws d WHERE NOT EXISTS (
    SELECT 1 FROM pacing_apps a WHERE a.upid = d.upid AND a.app_token = d.token
  )
), health AS (
  SELECT coalesce(sum(CASE WHEN severity = 'data_loss' THEN value END), 0) AS loss,
         coalesce(sum(CASE WHEN name IN ('frame_timeline_event_parser_errors', 'frame_timeline_unpaired_end_event',
           'ftrace_bundle_tokenizer_errors', 'sorter_push_event_out_of_order', 'systrace_parse_failure')
           AND severity = 'error' THEN value END), 0) AS import_errors,
         coalesce(sum(CASE WHEN name IN ('frame_timeline_event_parser_errors', 'frame_timeline_unpaired_end_event')
           AND severity = 'info' THEN value END), 0) AS import_notices,
         coalesce(sum(CASE WHEN name = 'slice_max_depth_exceeded' THEN value END), 0) AS depth_errors,
         (SELECT count(*) > 0 AND count(*) = sum(ts = clock_value)
          FROM clock_snapshot WHERE clock_id = 6 AND machine_id = 0) AS boottime_verified
  FROM stats
)
SELECT c.*, f.display_id, f.display_upid, f.presented, f.display_status, health.*
FROM health LEFT JOIN candidates c ON 1
LEFT JOIN pacing_displays f USING (display_token)
ORDER BY coalesce(c.app_start, c.draw_ts), c.app_id, c.pose_id, c.scope_id, f.display_id;
