-- SurfaceFlinger's completed presentation, associated with the app's Choreographer token.
-- Derived from T-018/frames.sql. Query the full trace so ancestry is available.
CREATE PERFETTO TABLE t020_main AS
SELECT t.upid, s.*
FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
JOIN process p USING (upid)
WHERE t.tid = p.pid AND (p.name = 'com.acp.snakemath' OR t.upid IN (
  SELECT DISTINCT t.upid FROM slice s
  JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
  JOIN process p USING (upid) WHERE t.tid = p.pid AND s.name GLOB 'SM.t020.start run=*'
));

CREATE PERFETTO TABLE t020_draws AS
WITH ranked AS (
  SELECT d.id, d.upid, d.ts, d.name, identify.name AS identity, work.name AS work, a.name AS frame_scope,
         board.dur AS record_ns, prep.dur AS prepare_ns,
         row_number() OVER (
           PARTITION BY d.id, a.name GLOB 'Choreographer#doFrame - resynced to *'
           ORDER BY a.depth DESC, a.ts DESC, a.id DESC
         ) AS nearest
  FROM t020_main d
  JOIN ancestor_slice(d.parent_id) a ON (a.name GLOB 'Choreographer#doFrame [0-9]*'
    OR a.name GLOB 'Choreographer#doFrame - resynced to [0-9]*')
    AND a.dur > 0 AND a.ts <= d.ts AND a.ts + a.dur >= d.ts
  LEFT JOIN t020_main identify ON identify.parent_id = d.parent_id AND identify.name GLOB 'SM.renderer.identity *'
  LEFT JOIN t020_main work ON work.parent_id = d.parent_id AND work.name GLOB 'SM.mesh req=*'
  LEFT JOIN t020_main board ON board.id = d.parent_id AND board.name = 'SM.board.draw'
  LEFT JOIN t020_main prep ON prep.parent_id = d.parent_id AND prep.name = 'SM.board.prepare'
  WHERE d.name GLOB 'SM.board.pose *'
)
SELECT *,
       cast(CASE WHEN frame_scope GLOB 'Choreographer#doFrame - resynced to *'
                 THEN substr(frame_scope, length('Choreographer#doFrame - resynced to ') + 1)
                 ELSE substr(frame_scope, length('Choreographer#doFrame ') + 1) END AS INT) AS token
FROM ranked WHERE nearest = 1;

WITH displayed AS (
  SELECT f.display_frame_token, max(f.ts + f.dur) AS presented
  FROM actual_frame_timeline_slice f JOIN process p USING (upid)
  WHERE p.name = '/system/bin/surfaceflinger' AND f.dur > 0 AND f.present_type NOT LIKE '%Dropped%'
  GROUP BY f.display_frame_token
), candidates AS (
  SELECT a.upid, a.display_frame_token, f.presented, d.*,
         row_number() OVER (PARTITION BY a.upid, a.display_frame_token
           ORDER BY a.ts DESC, d.ts DESC, a.id DESC, d.id DESC) AS latest
  FROM actual_frame_timeline_slice a JOIN displayed f USING (display_frame_token)
  LEFT JOIN t020_draws d ON d.upid = a.upid AND d.token = a.surface_frame_token AND d.ts <= f.presented
  WHERE a.upid IN (SELECT DISTINCT upid FROM t020_main)
    AND a.dur > 0 AND a.layer_name GLOB '*com.acp.snakemath*MainActivity*'
    AND a.present_type NOT LIKE '%Dropped%'
), health AS (
  SELECT
    coalesce(sum(CASE WHEN severity = 'data_loss' THEN value ELSE 0 END), 0) AS loss,
    coalesce(sum(CASE WHEN severity = 'error' AND name IN (
      'frame_timeline_event_parser_errors', 'frame_timeline_unpaired_end_event',
      'ftrace_bundle_tokenizer_errors', 'sorter_push_event_out_of_order',
      'systrace_parse_failure') THEN value ELSE 0 END), 0) AS import_errors,
    coalesce(sum(CASE WHEN name = 'slice_max_depth_exceeded' THEN value ELSE 0 END), 0) AS depth_errors
  FROM stats
)
SELECT upid, presented, substr(str_split(identity, ' ', 1), 5) AS run_id,
       substr(str_split(identity, ' ', 2), 6) AS mode,
       substr(str_split(work, ' ', 1), 5) AS requested_mode,
       substr(str_split(work, ' ', 2), 5) AS effective_mode,
       cast(substr(str_split(name, ' ', 1), 3) AS INT) AS session,
       cast(substr(str_split(name, ' ', 2), 3) AS INT) AS head,
       cast(substr(str_split(name, ' ', 6), 3) AS INT) AS eligible,
       cast(substr(str_split(name, ' ', 7), 3) AS INT) AS copies,
       cast(substr(str_split(work, ' ', 3), 3) AS INT) AS phase,
       cast(substr(str_split(work, ' ', 5), 3) AS INT) AS paths,
       cast(substr(str_split(work, ' ', 6), 3) AS INT) AS calls,
       cast(substr(str_split(work, ' ', 7), 3) AS INT) AS triangles,
       cast(substr(str_split(work, ' ', 8), 3) AS INT) AS head_preparations,
       cast(substr(str_split(work, ' ', 9), 3) AS INT) AS spot_preparations,
       record_ns, prepare_ns, loss, import_errors, depth_errors
FROM candidates CROSS JOIN health
WHERE latest = 1 ORDER BY presented, upid;
