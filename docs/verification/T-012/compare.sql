-- Read one T-012 capture with Trace Processor --full-sort.
CREATE PERFETTO TABLE sm_threads AS
SELECT t.utid, t.upid, t.tid = p.pid AS is_main, t.name
FROM thread t JOIN process p USING (upid) WHERE p.name = 'com.acp.snakemath';

CREATE PERFETTO TABLE sm_markers AS
SELECT s.id, s.ts, s.parent_id, s.name, parent.name AS event, t.upid
FROM slice s JOIN thread_track tt ON tt.id = s.track_id
JOIN sm_threads t USING (utid) JOIN slice parent ON parent.id = s.parent_id
WHERE t.is_main AND s.name GLOB 'SM.*';

CREATE PERFETTO TABLE sm_fixture AS
SELECT upid, ts, event, substr(str_split(name, ' ', 1), 5) AS run_id,
       substr(str_split(name, ' ', 2), 3) AS case_name,
       cast(substr(str_split(name, ' ', 3), 3) AS INT) AS replay,
       cast(substr(str_split(name, ' ', 4), 3) AS INT) AS session,
       cast(substr(str_split(name, ' ', 5), 3) AS INT) AS head
FROM sm_markers WHERE name GLOB 'SM.fixture.key *';

CREATE PERFETTO TABLE sm_moves AS
SELECT upid, ts, event, cast(substr(str_split(name, ' ', 1), 3) AS INT) AS session,
       cast(substr(str_split(name, ' ', 2), 3) AS INT) AS head,
       cast(substr(str_split(name, ' ', 3 + committed), 3) AS INT) AS length,
       substr(str_split(name, ' ', 4 + committed), 3) AS direction,
       cast(substr(str_split(name, ' ', 5 + committed), 3) AS INT) AS turn,
       cast(substr(str_split(name, ' ', 6 + committed), 3) AS INT) AS head_wrap,
       CASE WHEN committed THEN cast(substr(str_split(name, ' ', 8), 4) AS INT) END AS tail_wrap,
       cast(substr(str_split(name, ' ', 7 + 2 * committed), 3) AS INT) AS x,
       cast(substr(str_split(name, ' ', 8 + 2 * committed), 3) AS INT) AS y,
       CASE WHEN committed THEN cast(substr(str_split(name, ' ', 3), 3) AS INT) END AS result_head
FROM (SELECT *, event = 'SM.classic.commit' AS committed FROM sm_markers
      WHERE event IN ('SM.classic.plan', 'SM.classic.commit'));

CREATE PERFETTO TABLE sm_board_frames AS
-- Vivo traces can retain older doFrame scopes as open ancestors (dur = -1).
-- A draw belongs to its innermost completed frame, never all enclosing tokens.
WITH framed_draws AS (
  SELECT d.*, a.name AS frame_name,
         row_number() OVER (PARTITION BY d.id ORDER BY a.depth DESC, a.ts DESC, a.id DESC) AS nearest
  FROM sm_markers d LEFT JOIN ancestor_slice(d.parent_id) a
    ON a.name GLOB 'Choreographer#doFrame [0-9]*'
    AND a.dur > 0 AND a.ts <= d.ts AND a.ts + a.dur >= d.ts
  WHERE d.event = 'SM.board.draw' AND d.name GLOB 'SM.board.pose *'
)
SELECT d.upid, d.ts, d.id, d.parent_id AS draw_id,
       cast(substr(str_split(d.name, ' ', 1), 3) AS INT) AS session,
       cast(substr(str_split(d.name, ' ', 2), 3) AS INT) AS head,
       cast(substr(str_split(d.name, ' ', 3), 3) AS INT) AS length,
       substr(str_split(d.name, ' ', 4), 3) AS direction,
       cast(substr(str_split(d.name, ' ', 5), 3) AS INT) AS turn,
       cast(substr(str_split(d.name, ' ', 6), 3) AS INT) AS eligible,
       cast(substr(str_split(d.name, ' ', 7), 3) AS INT) AS copies,
       cast(substr(d.frame_name, length('Choreographer#doFrame ') + 1) AS INT) AS frame_token
FROM framed_draws d WHERE d.nearest = 1;

CREATE PERFETTO TABLE sm_app_frames AS
SELECT DISTINCT f.upid, f.surface_frame_token AS frame_token, f.display_frame_token AS display_token,
       f.present_type
FROM actual_frame_timeline_slice f JOIN process p USING (upid)
WHERE p.name = 'com.acp.snakemath' AND f.dur > 0
  AND f.layer_name GLOB '*com.acp.snakemath*MainActivity*';

CREATE PERFETTO TABLE sm_displays AS
WITH screen AS (
  SELECT f.display_frame_token, max(f.ts + f.dur) AS presented
  FROM actual_frame_timeline_slice f JOIN process p USING (upid)
  WHERE p.name = '/system/bin/surfaceflinger' AND f.dur > 0
    AND coalesce(f.present_type, '') NOT LIKE '%Dropped%'
  GROUP BY f.display_frame_token
), app AS (
  SELECT af.upid, af.display_token, screen.presented, max(b.ts) AS last_draw_ts
  FROM sm_app_frames af JOIN screen ON screen.display_frame_token = af.display_token
  LEFT JOIN sm_board_frames b USING (upid, frame_token)
  WHERE af.present_type NOT LIKE '%Dropped%'
  GROUP BY af.upid, af.display_token, screen.presented
)
SELECT *, lag(presented) OVER (PARTITION BY upid ORDER BY presented, display_token) AS previous,
          lag(last_draw_ts) OVER (PARTITION BY upid ORDER BY presented, display_token) AS previous_draw_ts
FROM app;

CREATE PERFETTO TABLE sm_windows AS
SELECT w.*, setup.ts AS setup_ts, finish.ts AS finish_ts, p.ts AS plan_ts, m.ts AS commit_ts,
       w.event = 'SM.fixture.crossing' AS control,
       CASE WHEN w.event = 'SM.fixture.crossing' THEN 'UP'
            WHEN w.case_name IN ('interior_turn', 'turn_at_wrap') THEN 'RIGHT' ELSE 'UP' END AS expected_direction,
       CASE WHEN w.case_name IN ('interior_straight','interior_turn') THEN 1 ELSE 2 END AS expected_copies,
       p.length = 11 AND m.length = 11 AND m.result_head = w.head + 1 AND
       p.direction = m.direction AND p.turn = m.turn AND p.head_wrap = m.head_wrap AND m.tail_wrap = 0 AND
       p.x = m.x AND p.y = m.y AND
       CASE WHEN w.event = 'SM.fixture.crossing' THEN
           m.direction = 'UP' AND m.turn = 0 AND m.head_wrap = 1 AND m.x = 6 AND m.y = 15
       WHEN w.case_name = 'interior_straight' THEN
           m.direction = 'UP' AND m.turn = 0 AND m.head_wrap = 0 AND m.x = 6 AND m.y = 2
       WHEN w.case_name = 'interior_turn' THEN
           m.direction = 'RIGHT' AND m.turn = 1 AND m.head_wrap = 0 AND m.x = 7 AND m.y = 3
       WHEN w.case_name = 'straight_wrap' THEN
           m.direction = 'UP' AND m.turn = 0 AND m.head_wrap = 0 AND m.x = 6 AND m.y = 14
       WHEN w.case_name = 'turn_at_wrap' THEN
           m.direction = 'RIGHT' AND m.turn = 1 AND m.head_wrap = 0 AND m.x = 7 AND m.y = 15 END
       AS qualified_move,
       setup.ts - initial.ts >= 3000000000 AND first.direction = 'UP' AND first.turn = 0
       AND first.x = 6 AND first.y = CASE WHEN w.case_name GLOB 'interior_*' THEN 4 ELSE 0 END
       AND first.head_wrap = 0 AND first.tail_wrap = 0 AND first.length = 11
       AND (w.event = 'SM.fixture.crossing' OR
            (second.direction = 'UP' AND second.turn = 0 AND second.tail_wrap = 0 AND second.length = 11
             AND second.x = 6 AND second.y = CASE WHEN w.case_name GLOB 'interior_*' THEN 3 ELSE 15 END
             AND second.head_wrap = (w.case_name NOT GLOB 'interior_*')))
       AS qualified_lead_in
FROM sm_fixture w
LEFT JOIN sm_fixture setup ON setup.upid = w.upid AND setup.run_id = w.run_id
  AND setup.session = w.session AND setup.event = 'SM.fixture.setup'
LEFT JOIN sm_fixture finish ON finish.upid = w.upid AND finish.run_id = w.run_id
  AND finish.session = w.session AND finish.event = 'SM.fixture.after'
LEFT JOIN sm_fixture initial ON initial.upid = w.upid AND initial.run_id = w.run_id
  AND initial.case_name = w.case_name AND initial.event = 'SM.fixture.case'
LEFT JOIN sm_moves p ON p.upid = w.upid AND p.session = w.session AND p.head = w.head
  AND p.event = 'SM.classic.plan'
LEFT JOIN sm_moves m ON m.upid = w.upid AND m.session = w.session AND m.head = w.head
  AND m.event = 'SM.classic.commit'
LEFT JOIN sm_moves first ON first.upid = w.upid AND first.session = w.session AND first.head = setup.head
  AND first.event = 'SM.classic.commit'
LEFT JOIN sm_moves second ON second.upid = w.upid AND second.session = w.session AND second.head = setup.head + 1
  AND second.event = 'SM.classic.commit'
WHERE w.event IN ('SM.fixture.target', 'SM.fixture.crossing');

CREATE PERFETTO TABLE sm_window_frames AS
SELECT w.run_id, w.replay, w.control, b.id, b.ts, b.draw_id, b.frame_token, af.display_token,
       w.plan_ts, w.commit_ts, w.setup_ts,
       b.copies, b.length = 11 AND b.eligible AND b.direction = w.expected_direction AND
         b.turn = (w.expected_direction = 'RIGHT') AND (w.control OR b.copies = w.expected_copies) AS qualified,
       af.present_type LIKE '%Dropped%' AS dropped,
       d.presented, d.previous, d.previous_draw_ts, w.upid
FROM sm_windows w JOIN sm_board_frames b USING (upid, session, head)
LEFT JOIN sm_app_frames af USING (upid, frame_token)
LEFT JOIN sm_displays d ON d.upid = af.upid AND d.display_token = af.display_token
  AND af.present_type NOT LIKE '%Dropped%' AND d.presented >= b.ts
WHERE b.ts >= w.plan_ts AND b.ts < w.finish_ts;

CREATE PERFETTO TABLE sm_gaps AS
SELECT DISTINCT f.run_id, f.replay, f.control, f.upid, f.presented, f.previous,
       f.presented - f.previous AS gap,
       CASE WHEN prev.head = w.head THEN 'inside' ELSE 'entry' END AS boundary
FROM sm_window_frames f JOIN sm_windows w USING (run_id, replay, control)
JOIN sm_board_frames prev ON prev.upid = f.upid AND prev.ts = f.previous_draw_ts
  AND prev.session = w.session AND prev.head IN (w.head - 1, w.head) AND prev.eligible
WHERE f.qualified AND f.presented IS NOT NULL AND f.previous_draw_ts >= f.setup_ts
UNION
SELECT DISTINCT w.run_id, w.replay, w.control, w.upid, d.presented, d.previous,
       d.presented - d.previous AS gap, 'exit' AS boundary
FROM sm_windows w JOIN sm_displays d USING (upid)
JOIN sm_board_frames prev ON prev.upid = d.upid AND prev.ts = d.previous_draw_ts
  AND prev.session = w.session AND prev.head = w.head AND prev.eligible
JOIN sm_board_frames next ON next.upid = d.upid AND next.ts = d.last_draw_ts
  AND next.session = w.session AND next.head = w.head + 1 AND next.eligible
WHERE prev.ts >= w.plan_ts AND next.ts BETWEEN w.commit_ts AND w.finish_ts
  AND prev.length = 11 AND prev.direction = w.expected_direction
  AND prev.turn = (w.expected_direction = 'RIGHT') AND (w.control OR prev.copies = w.expected_copies);

-- These are capture-wide health receipts. Evaluate any positive loss before including a replay.
SELECT 'health' AS section, name, idx, value FROM stats
WHERE severity IN ('data_loss', 'error') AND value > 0 ORDER BY name, idx;

SELECT 'markers' AS section, event, count(*) AS samples FROM sm_markers
WHERE name GLOB 'SM.fixture.key *' OR name GLOB 'SM.plan.facts *'
   OR name GLOB 'SM.move.facts *' OR name GLOB 'SM.board.pose *'
GROUP BY event ORDER BY event;

WITH frames AS (
  SELECT run_id, replay, control, count(DISTINCT id) AS draws,
         count(DISTINCT CASE WHEN NOT qualified THEN id END) AS wrong_draws,
         count(DISTINCT CASE WHEN presented IS NOT NULL THEN display_token END) AS displayed_all,
         count(DISTINCT CASE WHEN presented IS NOT NULL AND qualified THEN display_token END) AS displayed,
         count(DISTINCT CASE WHEN dropped THEN id END) AS dropped_draws,
         count(DISTINCT CASE WHEN presented IS NULL AND NOT coalesce(dropped, 0) THEN id END) AS unjoined_draws,
         min(copies) AS min_copies, max(copies) AS max_copies
  FROM sm_window_frames GROUP BY run_id, replay, control
), gaps AS (
  SELECT run_id, replay, control, sum(boundary = 'inside') AS inside_gaps,
         sum(boundary = 'inside' AND gap > 100000000) AS inside_over_100ms,
         sum(boundary = 'inside' AND gap > 500000000) AS inside_over_500ms,
         round(max(CASE WHEN boundary = 'inside' THEN gap END) / 1e6, 2) AS max_inside_ms,
         round(max(CASE WHEN boundary = 'entry' THEN gap END) / 1e6, 2) AS entry_ms,
         round(max(CASE WHEN boundary = 'exit' THEN gap END) / 1e6, 2) AS exit_ms
  FROM sm_gaps GROUP BY run_id, replay, control
)
SELECT 'window' AS section, w.run_id, w.case_name, replay, control, w.head,
       w.qualified_move, w.qualified_lead_in, round((w.commit_ts - w.plan_ts) / 1e6, 2) AS interval_ms,
       w.finish_ts IS NOT NULL AS finished,
       EXISTS (
           SELECT 1 FROM sm_board_frames post JOIN sm_app_frames af USING (upid, frame_token)
           JOIN sm_displays d USING (upid, display_token)
           WHERE post.upid = w.upid AND post.session = w.session AND post.head = w.head + 1
             AND post.eligible AND post.ts BETWEEN w.commit_ts AND w.finish_ts
             AND af.present_type NOT LIKE '%Dropped%'
             AND d.presented >= post.ts
       ) AS displayed_next_pose,
       frames.draws, frames.wrong_draws, frames.displayed_all, frames.displayed,
       frames.dropped_draws, frames.unjoined_draws, frames.min_copies, frames.max_copies,
       gaps.inside_gaps, gaps.inside_over_100ms, gaps.inside_over_500ms, gaps.max_inside_ms, gaps.entry_ms, gaps.exit_ms
FROM sm_windows w LEFT JOIN frames USING (run_id, replay, control)
LEFT JOIN gaps USING (run_id, replay, control) ORDER BY w.run_id, replay, control DESC;

WITH ranked_gaps AS (
  SELECT *, row_number() OVER (PARTITION BY run_id, replay, control, boundary ORDER BY gap DESC, presented) AS rank
  FROM sm_gaps
), ranked_slices AS (
  SELECT g.run_id, g.replay, g.control, g.boundary, g.gap, t.name AS thread, s.name AS slice, s.dur,
         min(s.ts + s.dur, g.presented) - max(s.ts, g.previous) AS overlap,
         row_number() OVER (PARTITION BY g.run_id, g.replay, g.control, g.boundary, t.name
           ORDER BY min(s.ts + s.dur, g.presented) - max(s.ts, g.previous) DESC) AS rank
  FROM ranked_gaps g JOIN sm_threads t ON t.upid = g.upid
  JOIN thread_track tt USING (utid)
  JOIN slice s ON s.track_id = tt.id AND s.ts < g.presented AND s.ts + s.dur > g.previous
  WHERE g.rank = 1 AND (t.is_main OR t.name = 'RenderThread') AND
    (s.name IN ('postAndWait','flush commands','Record View#draw()','syncAndDrawFrame',
                'dequeueBuffer','eglSwapBuffersWithDamageKHR','SM.board.draw','SM.board.prepare')
           OR s.name GLOB 'Texture upload(*) *' OR s.name GLOB '*wait*Fence*')
)
SELECT 'longest-gap-overlap' AS section, run_id, replay, control, boundary, round(gap / 1e6, 2) AS gap_ms,
       thread, slice, round(dur / 1e6, 2) AS slice_ms, round(overlap / 1e6, 2) AS overlap_ms
FROM ranked_slices WHERE rank <= 3 ORDER BY run_id, replay, control DESC, boundary, thread, overlap DESC;
