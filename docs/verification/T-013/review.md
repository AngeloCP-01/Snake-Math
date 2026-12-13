# T-013 read-only review

The independent review found no Critical or Important issues. It verified
125 build inputs and 12 retained hashes, reconstructed the T-012 fixture
from the scoped diff, and reproduced the analysis and health CSVs from all
six successful raw captures.

The reviewer independently checked all app-to-display tokens, including
unpresented candidates and the following pose. All 188 Vivo target draws
and 99 crossing draws had unique app-frame and SurfaceFlinger associations.
Every replay had a uniquely presented following pose. The 172 target
and 91 crossing gaps inside their windows matched the reported counts.
The entry and exit gaps matched too, including every crossing exit shared
with the corresponding target entry. [Comparison data](receipts/vivo-comparison.json)

## Deferred minor findings

- A future negative ready-shape test can stop instrumentation before the
  structured result is written. The RED runner log preserved the actual
  assertion and coordinates. [ISS-021](../../issues/ISS-021-fixture-assertion-result-receipt.md)
- The reusable SQL audit counts presented tokens for measured draws. It
  can miss a second unpresented token on a draw or multiple tokens for
  the following pose. The independent raw check tested both conditions
  and found neither in the retained traces. [Frame audit](frame-audit.sql)

Ordinary-play stall causation and visibility in Android Studio's Running
Devices window remain outside the observed evidence.
