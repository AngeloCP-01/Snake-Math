-- Check whether Vivo import errors affected the controlled game windows.
WITH fixture AS (
  SELECT s.ts, s.name, parent.name AS event
  FROM slice s JOIN slice parent ON parent.id = s.parent_id
  WHERE s.name GLOB 'SM.fixture.key *'
), setup AS (
  SELECT ts, str_split(name, ' ', 4) AS session FROM fixture WHERE event = 'SM.fixture.setup'
), finish AS (
  SELECT ts, str_split(name, ' ', 4) AS session FROM fixture WHERE event = 'SM.fixture.after'
), play AS (
  SELECT setup.ts AS start_ts, finish.ts AS end_ts FROM setup JOIN finish USING (session)
), kills AS (
  SELECT e.ts, p.name AS source,
         a.string_value GLOB 'Kill ''com.acp.snakemath.test''*' AS companion
  FROM ftrace_event e JOIN args a USING (arg_set_id)
  JOIN thread t USING (utid) JOIN process p USING (upid)
  WHERE e.name = 'print' AND a.key = 'buf' AND a.string_value GLOB 'Kill *'
)
SELECT 'android-trace-health' AS section, count(*) AS lmkd_prints,
       coalesce(sum(companion), 0) AS companion_process_prints,
       coalesce(sum(EXISTS(SELECT 1 FROM play WHERE kills.ts BETWEEN start_ts AND end_ts)), 0)
         AS prints_during_play,
       coalesce(sum(companion AND EXISTS(SELECT 1 FROM play WHERE kills.ts BETWEEN start_ts AND end_ts)), 0)
         AS companion_prints_during_play,
       (SELECT value FROM stats WHERE name = 'systrace_parse_failure' LIMIT 1) AS parse_errors,
       (SELECT count(*) FROM stats WHERE severity = 'data_loss' AND value > 0) AS reported_loss_stats
FROM kills WHERE source = '/system/bin/lmkd';
