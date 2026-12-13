# T-015 implementation review

A read-only Superpowers reviewer used `gpt-6.3-astra` high and compared 16 Kotlin files with the saved checkout. The reviewer verified the culling envelope, combined moving paths, retained clips, release hooks and draw order. Device verification remained with the implementing session. [Baseline](receipts/baseline.json), [qualification](receipts/api34-qualification.json)

| Finding | Resolution |
| --- | --- |
| Trace Processor can label the cold-start process `zygote64`. A process-name filter lost frames and swipes in the first ordinary API 34 capture. | Match an app renderer identity plus its MainActivity frame layer. Continue checking run, mode, and replay PID. Reanalyze copies of both gesture captures. [Recheck](receipts/process-name-recheck.log) |
| An ambiguous draw could hide its earlier claim on an app token. | Count all distinct draw claims before screening ambiguous draws. [Failing test](receipts/token-claims-red.log), [passing suite](receipts/token-claims-green.log) |
| A later unique display could receive credit for a swipe whose earlier display remained ambiguous. | Count the swipe as unmatched when an earlier plausible display remains unresolved. [Failing test](receipts/swipe-first-display-red.log), [passing suite](receipts/swipe-first-display-green.log) |
| The upload verdict could miss a candidate upload outside the first 25 seconds or count a freeze with ambiguous RenderThread association as suppression. | Require no signatures across the complete eligible candidate windows and treat an ambiguous freeze as inconclusive for upload suppression. [Failing test](receipts/upload-verdict-red.log), [passing suite](receipts/upload-verdict-green.log) |
| A swap timestamp from one slice could be combined with the duration of another. | Compute overlap using each actual swap slice from the associated RenderThread frame. |
| Shading totals could understate missing observations. | Report distinct eligible draws and missing draw facts next to each total. |
| Comparison order and eligibility could depend on stale summaries. | Check attempt status, qualification failure receipts and actual manifest timestamps. Preserve interrupted series in the register. |
