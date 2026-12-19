# Bento 1.9.2 • Pre-release

The Ledger keeps five completed days plus today. ShopReports trims old saves and distinguishes interrupted clocks from legacy partial tracking. RegisterBlockEntity aligns before sales and on ticks for every schedule. Rewinds retain open totals, and a forward jump settles only the recorded day. A register that resumes after a gap marks the report interrupted.

ReportScreen groups incoming snapshots by shop. Recent sleepers get a popup. Awake players get a slide-in ReportCard with a configurable O shortcut and a clickable chat link to the same snapshot. Staff cards take priority. The notice shares their placement and scale. The last five links are available in the current world. Reports uses the existing morningReports preference for both. Ledger access is independent. The five animated stars and sound sliders are unchanged.

Due Date is optional. The auxiliary art-generators folder is separate from the game build. For ent_preview.py set VILLAGER_TEXTURE to your local villager texture.

Reputation and customer satisfaction are in the register and daily reports. Reputation stores actual changes in quarter points by category and counts customer outcomes separately. ShopReports snapshots the totals before clearing them at dawn. The five-star buffer and fractional credit survive saves. Older reports remain sales-only.

Next feature is the curated menu and dining overhaul. See ROADMAP.md. Keep scoring at the final outcome and avoid charging players twice for order failures.

For 1.9.0, verified 39 standalone Bento GameTests and 14 Due Date tests with the 1.9.0 JAR installed. Checked the register and switching between Service and Sales with simulated visits at GUI scale 2. Live multiplayer and long-run balance still need playtesting.

1.9.1 passed 40 standalone GameTests including a four-player team scenario on an embedded test server. Checked the compact badge, second team page, /bento dev preview and opening its sample report at GUI scale 2. Live remote clients and multiplayer latency remain untested.

1.9.2 passed 40 standalone GameTests. Verified solo Team view, seven-person owner view and report preview at GUI scale 2 with a client fixture.
