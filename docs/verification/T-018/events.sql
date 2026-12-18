WITH app_processes AS (
  SELECT upid FROM process WHERE name = 'com.acp.snakemath'
  UNION
  SELECT DISTINCT t.upid
  FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
  JOIN process p USING (upid)
  WHERE t.tid = p.pid AND s.name GLOB 'SM.renderer.identity run=* mode=*'
    AND EXISTS (SELECT 1 FROM actual_frame_timeline_slice f WHERE f.upid = t.upid
                AND f.layer_name GLOB '*com.acp.snakemath*MainActivity*')
)
SELECT s.id, s.parent_id, t.upid, p.pid, s.ts, s.dur, s.name
FROM slice s
JOIN thread_track tt ON tt.id = s.track_id
JOIN thread t USING (utid)
JOIN process p USING (upid)
JOIN app_processes USING (upid)
WHERE t.tid = p.pid
  AND (s.name GLOB 'SM.swipe *' OR s.name GLOB 'SM.swipe.out *'
       OR s.name GLOB 'SM.wrap.draw *' OR s.name GLOB 'SM.wrap.work *'
       OR s.name GLOB 'SM.shading *' OR s.name GLOB 'SM.classic.pause *'
       OR s.name = 'SM.classic.commit'
       OR s.name GLOB 'SM.plan.facts *' OR s.name GLOB 'SM.move.facts *')
ORDER BY s.ts, s.id;
