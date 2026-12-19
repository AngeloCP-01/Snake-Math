-- Owner facts and independent replay/clock boundaries on the app main thread.
SELECT t.upid, s.ts, s.id, s.name
FROM slice s JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
JOIN process p USING (upid)
WHERE t.tid = p.pid AND (p.name = 'com.acp.snakemath' OR t.upid IN (
  SELECT DISTINCT t.upid FROM slice s
  JOIN thread_track tt ON tt.id = s.track_id JOIN thread t USING (utid)
  WHERE s.name GLOB 'SM.t02[01].start run=*'
))
AND (s.name GLOB 'SM.t02[01].*' OR s.name GLOB 'SM.swipe *'
     OR s.name GLOB 'SM.swipe.out *' OR s.name GLOB 'SM.classic.pause *'
     OR s.name GLOB 'SM.plan.facts *' OR s.name GLOB 'SM.move.facts *')
ORDER BY s.ts, s.id;
