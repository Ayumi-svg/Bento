# Bento 1.8.3 • Pre-release

The Ledger keeps five completed days plus today. ShopReports trims old saves and distinguishes interrupted clocks from legacy partial tracking. RegisterBlockEntity aligns before sales and on ticks for every schedule. Rewinds retain open totals, and a forward jump settles only the recorded day. A register that resumes after a gap marks the report interrupted.

ReportScreen groups incoming snapshots by shop. Recent sleepers get a popup. Awake players get a clickable chat link to a client-side snapshot. The last five links are available in the current world. Reports uses the existing morningReports preference for both. Ledger access is independent. The five animated stars and sound sliders are unchanged.

Due Date is optional. The auxiliary art-generators folder is separate from the game build. For ent_preview.py set VILLAGER_TEXTURE to your local villager texture.

Verification: 34 standalone GameTests passed on Java 21 and NeoForge 21.1.268. Checked the report with a long name at GUI scales 2 and 3 using an isolated client fixture. Live multiplayer sleep, chat clicks, reconnect, actual chunk unload and paired Due Date play remain manual checks.
