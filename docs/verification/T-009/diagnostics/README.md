# T-009 diagnostic archive

The two large text receipts are published as lossless gzip files:

- [Phone measurement logcat](phone-measurement-logcat.txt.gz)
- [Measurement thread diagnostic](measurement-thread-diagnostic.txt.gz)

[Archive hashes](archive-hashes.json) record original/archive sizes and the matching SHA-256 of original and decompressed bytes, verified on 2026-11-30. The original uncompressed files remain ignored in the originating checkout; they are not additional evidence or edits to these receipts. Other diagnostic files retain their original format. Failed measurements and ANRs remain unresolved.

To inspect an archive in PowerShell, open the `.gz` file with `System.IO.Compression.GZipStream` in Decompress mode and copy it to a local text file. Standard gzip tools can also decompress it. Verify the resulting SHA-256 against `archive-hashes.json`; the text may be large.
