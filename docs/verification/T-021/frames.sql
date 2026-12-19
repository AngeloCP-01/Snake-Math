-- Keep pose, scope, app layer, SurfaceFlinger and submission alternatives visible.
-- Run with --full-sort so the ancestry is complete. Do not rank token matches.
CREATE PERFETTO TABLE timing_processes AS
SELECT upid FROM process WHERE name = 'com.acp.snakemath'
UNION
SELECT t.upid FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
WHERE s.name GLOB 'SM.t02[01].start run=*';

CREATE PERFETTO TABLE timing_main AS
SELECT t.upid, s.*
FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
JOIN process p USING (upid) JOIN timing_processes USING (upid)
WHERE t.tid = p.pid;

CREATE PERFETTO TABLE timing_draws AS
SELECT d.upid, d.id AS pose_id, d.ts AS draw_ts, d.name AS pose,
       a.id AS scope_id, a.name AS scope_name, a.ts AS scope_start,
       cast(substr(a.name, CASE WHEN a.name GLOB '*resynced to *'
         THEN length('Choreographer#doFrame - resynced to ') + 1
         ELSE length('Choreographer#doFrame ') + 1 END) AS INT) AS token,
       i.id AS identity_id, i.name AS identity, w.id AS work_id, w.name AS work
FROM timing_main d
LEFT JOIN ancestor_slice(d.parent_id) a ON (a.name GLOB 'Choreographer#doFrame [0-9]*'
    OR a.name GLOB 'Choreographer#doFrame - resynced to [0-9]*')
    AND a.dur > 0 AND a.ts <= d.ts AND d.ts <= a.ts + a.dur
LEFT JOIN timing_main i ON i.parent_id = d.parent_id AND i.name GLOB 'SM.renderer.identity *'
LEFT JOIN timing_main w ON w.parent_id = d.parent_id AND w.name GLOB 'SM.mesh req=*'
WHERE d.name GLOB 'SM.board.pose *';

CREATE PERFETTO TABLE timing_apps AS
SELECT a.upid, a.id AS app_id, a.surface_frame_token AS app_token, a.display_frame_token AS display_token,
       a.layer_name, a.ts AS app_start, a.ts + a.dur AS app_end, a.present_type AS app_status
FROM actual_frame_timeline_slice a JOIN timing_processes USING (upid)
WHERE a.dur > 0 AND a.layer_name GLOB '*com.acp.snakemath*MainActivity*';

CREATE PERFETTO TABLE timing_displays AS
SELECT f.upid AS display_upid, f.display_frame_token AS display_token, f.id AS display_id,
       f.ts + f.dur AS presented, f.present_type AS display_status
FROM actual_frame_timeline_slice f JOIN process p USING (upid)
WHERE p.name = '/system/bin/surfaceflinger' AND f.dur > 0;

CREATE PERFETTO TABLE timing_renders AS
SELECT t.upid, s.id AS render_id, s.name AS render_name, s.ts AS render_start,
       s.ts + s.dur AS render_end, cast(substr(s.name, length('DrawFrames ') + 1) AS INT) AS token
FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
JOIN timing_processes USING (upid)
WHERE s.name GLOB 'DrawFrames [0-9]*' AND s.dur > 0;

-- Only a complete nested BLAST queue/acquire sequence can bracket a buffer post.
-- A swap with no matching queue and consumer is insufficient.
CREATE PERFETTO TABLE timing_posts AS
SELECT r.render_id, swap.id AS swap_id, outer_q.id AS queue_id, q.id AS post_id,
       queued.id AS queued_id, acquired.id AS acquire_id, queued.name AS consumer_name,
       q.ts AS post_start, q.ts + q.dur AS post_end
FROM slice q JOIN slice outer_q ON outer_q.id = q.parent_id AND outer_q.name = 'queueBuffer'
JOIN slice swap ON swap.id = outer_q.parent_id AND swap.name = 'eglSwapBuffersWithDamageKHR'
JOIN ancestor_slice(swap.id) a JOIN timing_renders r ON r.render_id = a.id
JOIN slice queued ON queued.parent_id = q.id
JOIN descendant_slice(q.id) acquired ON acquired.name = 'acquireBuffer' AND acquired.dur > 0
JOIN slice consumed ON consumed.parent_id = acquired.id AND consumed.name = queued.name
WHERE q.name = 'queueBuffer' AND q.dur > 0 AND q.track_id = swap.track_id AND a.track_id = q.track_id
  AND swap.dur > 0 AND outer_q.dur > 0 AND r.render_start <= swap.ts
  AND swap.ts <= outer_q.ts AND outer_q.ts <= q.ts AND q.ts <= queued.ts AND queued.ts <= acquired.ts
  AND acquired.ts + acquired.dur <= q.ts + q.dur AND q.ts + q.dur <= outer_q.ts + outer_q.dur
  AND outer_q.ts + outer_q.dur <= swap.ts + swap.dur AND swap.ts + swap.dur <= r.render_end
  AND queued.name GLOB 'VRI[[]MainActivity[]]*[(]BLAST Consumer[)]*:*';

WITH candidates AS (
  SELECT a.upid, d.pose_id, d.draw_ts, d.pose, d.scope_id, d.scope_name, d.scope_start,
         d.identity_id, d.identity, d.work_id, d.work,
         a.app_id, a.app_token, a.display_token, a.layer_name, a.app_start, a.app_end, a.app_status
  FROM timing_apps a LEFT JOIN timing_draws d ON d.upid = a.upid AND d.token = a.app_token
  UNION ALL
  SELECT d.upid, d.pose_id, d.draw_ts, d.pose, d.scope_id, d.scope_name, d.scope_start,
         d.identity_id, d.identity, d.work_id, d.work, NULL, d.token, NULL, NULL, NULL, NULL, NULL
  FROM timing_draws d WHERE NOT EXISTS (
    SELECT 1 FROM timing_apps a WHERE a.upid = d.upid AND a.app_token = d.token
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
SELECT c.*, f.display_id, f.display_upid, f.presented, f.display_status,
       r.render_id, r.render_name, r.render_start, r.render_end,
       q.swap_id, q.queue_id, q.post_id, q.queued_id, q.acquire_id, q.consumer_name, q.post_start, q.post_end,
       health.*
FROM health LEFT JOIN candidates c ON 1
LEFT JOIN timing_displays f USING (display_token)
LEFT JOIN timing_renders r ON r.upid = c.upid AND r.token = c.app_token AND c.pose_id IS NOT NULL
LEFT JOIN timing_posts q USING (render_id)
ORDER BY coalesce(c.app_start, c.draw_ts), c.app_id, c.pose_id, c.scope_id, f.display_id, q.post_id;
