WITH window(start_ns, end_ns) AS (VALUES (453733905319771, 453735661588231)),
target AS (
  SELECT t.utid FROM thread t JOIN process p USING (upid)
  WHERE p.name = 'com.acp.snakemath' AND t.name = 'RenderThread' AND p.pid = 9568
),
related_slices AS (
  SELECT 'slice' AS kind, s.ts, s.dur, p.name AS process, t.name AS thread, s.name AS detail
  FROM window w JOIN slice s ON s.ts < w.end_ns AND s.ts + s.dur > w.start_ns
  JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid) JOIN process p USING (upid)
  WHERE (p.name IN ('com.acp.snakemath', '/system/bin/surfaceflinger') OR s.name GLOB '*fence*')
    AND (s.name GLOB '*Buffer*' OR s.name GLOB '*buf*' OR lower(s.name) GLOB '*fence*')
),
wakes AS (
  SELECT 'scheduler' AS kind, st.ts, st.dur, p.name AS process, t.name AS thread,
         st.state || ' waker=' || coalesce(wt.name, '?') || ' blocked=' ||
         coalesce(st.blocked_function, '?') AS detail
  FROM window w JOIN thread_state st ON st.ts < w.end_ns AND st.ts + st.dur > w.start_ns
  JOIN target USING (utid) JOIN thread t USING (utid) JOIN process p USING (upid)
  LEFT JOIN thread wt ON wt.utid = st.waker_utid
),
displays AS (
  SELECT 'frame' AS kind, f.ts, f.dur, p.name AS process, '' AS thread,
         coalesce(f.layer_name, '') || ' app=' || f.surface_frame_token ||
         ' display=' || f.display_frame_token || ' ' || coalesce(f.present_type, '') AS detail
  FROM actual_frame_timeline_slice f JOIN process p USING (upid)
  WHERE f.display_frame_token = 52203921 AND p.name IN ('com.acp.snakemath', '/system/bin/surfaceflinger')
)
SELECT * FROM related_slices UNION ALL SELECT * FROM wakes UNION ALL SELECT * FROM displays
ORDER BY ts;
