# Bento 1.8.5 • Pre-release

The Ledger keeps five completed days plus today. ShopReports trims old saves and distinguishes interrupted clocks from legacy partial tracking. RegisterBlockEntity aligns before sales and on ticks for every schedule. Rewinds retain open totals, and a forward jump settles only the recorded day. A register that resumes after a gap marks the report interrupted.

ReportScreen groups incoming snapshots by shop. Recent sleepers get a popup. Awake players get a slide-in ReportCard with a configurable O shortcut and a clickable chat link to the same snapshot. Staff cards take priority. The notice shares their placement and scale. The last five links are available in the current world. Reports uses the existing morningReports preference for both. Ledger access is independent. The five animated stars and sound sliders are unchanged.

Due Date is optional. The auxiliary art-generators folder is separate from the game build. For ent_preview.py set VILLAGER_TEXTURE to your local villager texture.

Next feature is reputation and customer satisfaction. See ROADMAP.md.

Verification for 1.8.4: 34 standalone GameTests passed. In-game sample packets verified a single shop, a grouped loss and opening with O at GUI scale 2. Live multiplayer dawn, staff timing and paired Due Date remain manual checks.
Verification for 1.8.5: 34 standalone GameTests passed. Checked O and Right Shift on the same visible report card in Minecraft at GUI scale 2.
