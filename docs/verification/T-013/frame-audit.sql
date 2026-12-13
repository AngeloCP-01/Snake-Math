-- Append to T-012/compare.sql in a temporary query file. Run with --full-sort.
WITH per_draw AS (
  SELECT run_id, replay, control, id,
         count(DISTINCT frame_token) AS app_tokens,
         count(DISTINCT CASE WHEN presented IS NOT NULL THEN display_token END) AS presented_tokens
  FROM sm_window_frames
  GROUP BY run_id, replay, control, id
)
SELECT 'frame-associations' AS section, w.run_id, w.case_name, w.replay, w.control, w.session, w.head,
       count(d.id) AS draws,
       coalesce(sum(app_tokens != 1), 0) AS missing_app_tokens,
       coalesce(sum(presented_tokens > 1), 0) AS ambiguous_presentations
FROM sm_windows w LEFT JOIN per_draw d USING (run_id, replay, control)
GROUP BY w.run_id, w.case_name, w.replay, w.control, w.session, w.head
ORDER BY w.run_id, w.replay, w.control DESC;

-- Use all eligible gaps here. The T-012 report lists overlaps in each longest gap.
WITH candidates AS (
  SELECT g.run_id, g.replay, g.control, g.boundary,
         CASE WHEN t.is_main THEN 'main' ELSE 'RenderThread' END AS thread,
         s.name AS slice, s.dur, g.gap,
         min(s.ts + s.dur, g.presented) - max(s.ts, g.previous) AS overlap
  FROM sm_gaps g
  JOIN sm_threads t ON t.upid = g.upid
  JOIN thread_track tt USING (utid)
  JOIN slice s ON s.track_id = tt.id AND s.ts < g.presented AND s.ts + s.dur > g.previous
  WHERE (t.is_main OR t.name = 'RenderThread') AND s.dur > 0
    AND (s.name IN ('postAndWait', 'flush commands', 'dequeueBuffer',
                    'eglSwapBuffersWithDamageKHR')
         OR s.name GLOB 'Texture upload(*) *' OR s.name GLOB '*wait*Fence*')
), ranked AS (
  SELECT *, row_number() OVER (
    PARTITION BY run_id, replay, control, thread ORDER BY dur DESC, overlap DESC, gap DESC, boundary, slice
  ) AS rank
  FROM candidates
)
SELECT 'associated-waits' AS section, run_id, replay, control, boundary, thread, slice,
       round(dur / 1e6, 2) AS slice_ms, round(overlap / 1e6, 2) AS overlap_ms,
       round(gap / 1e6, 2) AS gap_ms
FROM ranked WHERE rank = 1 ORDER BY run_id, replay, control DESC, thread;
