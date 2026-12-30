# Bento 1.12.3

Fixed a crash that could occur when loading a world with mods that add custom item rarities. Bento now uses the Common base price for unfamiliar rarities when no other pricing rule applies. Vanilla pricing rules are unchanged.

The Ledger keeps five completed days plus today. ShopReports trims old saves and distinguishes interrupted clocks from legacy partial tracking. RegisterBlockEntity aligns before sales and on ticks for every schedule. Rewinds retain open totals, and a forward jump settles only the recorded day. A register that resumes after a gap marks the report interrupted.

ReportScreen groups incoming snapshots by shop. Recent sleepers get a popup. Awake players get a slide-in ReportCard with a configurable O shortcut. Staff cards take priority. The notice shares their placement and scale. Only the active card retains its snapshot. Reports uses the existing morningReports preference for both. Ledger access is independent. The five animated stars use separate recorded hits and share the existing sound controls.

Due Date is optional. The auxiliary art-generators folder is separate from the game build. For ent_preview.py set VILLAGER_TEXTURE to your local villager texture.

Reputation and customer satisfaction are in the register and daily reports. Reputation stores actual changes in quarter points by category and counts customer outcomes separately. ShopReports snapshots the totals before clearing them at dawn. The five-star buffer and fractional credit survive saves. Older reports remain sales-only.

Menu boards now persist nine listings per block. The kitchen holds eighteen stacks. Dining orders come from boards only. See README for controls and migration.

For 1.9.0, verified 39 standalone Bento GameTests and 14 Due Date tests with the 1.9.0 JAR installed. Checked the register and switching between Service and Sales with simulated visits at GUI scale 2. Live multiplayer and long-run balance still need playtesting.

1.9.1 passed 40 standalone GameTests including a four-player team scenario on an embedded test server. Checked the compact badge, second team page, /bento dev preview and opening its sample report at GUI scale 2. Live remote clients and multiplayer latency remain untested.

1.9.2 passed 40 standalone GameTests. Verified solo Team view, seven-person owner view and report preview at GUI scale 2 with a client fixture.

1.10.0 passed 42 standalone GameTests, including locked menu edits, stale selections, board migration and waiter pickup from slot 18. Client checks covered the menu and counter at scale 2 and Browse at scales 2 and 3. Live multiplayer and third-party food packs still need playtesting.

1.10.1 passed 42 standalone GameTests. Checked the Menu Board at GUI scales 2 and 3 and all nine icons in the creative inventory hotbar.

1.10.2 uses 18 shared 16×16 block textures. Checked all nine creative inventory icons and the placed shop in the client. All 42 standalone GameTests passed. Previous artwork is in f85ed5e.

1.11.0 passed all 43 standalone GameTests, including furniture placement and register packing. Checked all three finishes and adjacent shelves in the client. Verified the five audio onsets offline. Live audio, shaders and multiplayer still need playtesting. The guidebook is an icon only.

1.11.1 passed 43 standalone GameTests. Checked all finishes and adjacent shelves, the book in a creative inventory slot and Add held at GUI scales 2 and 3. Validated texture scale on 523 faces. No integration changes.

1.11.2 passed 43 standalone GameTests. Verified all 48 table connection and finish combinations for full surface coverage and expected leg counts. Client checks included single, square and L-shaped tables, all three finishes, adjacent shelves and both shop sign states. No changes to Due Date integration.

1.11.3 passed 43 standalone GameTests and 48 table geometry checks. Verified all finishes, three-pixel legs, menu boards and all five bright reaction sprites in the client. The final client-only shader change was checked in Minecraft after the server tests. No shader packs or live multiplayer tested.

1.11.4 passed 43 standalone GameTests and all 48 table geometry checks. Verified the three register finishes side by side, dining furniture and shelves in the client. All 63 block textures are 16×16. No integration changes.

1.11.5 passed 43 standalone GameTests. Inspected the front, side and rear views in all three finishes. Verified the creative tab references the guidebook item and its packaged sprite. No separate in-game tab screenshot.

1.12.0 passed 45 standalone GameTests including overlapping registers, persistent shelf links and milestone awards. Checked guide pages, goals and register finishes in the client. The sprite was transcribed from the rendered reference. Live multiplayer and shaders remain untested.

1.12.1 passed 45 standalone GameTests. Checked the HUD with short and 32-character names, seven guide chapters, two GUI scales and the Bento advancement root on world entry. Verified the 16×16 book and all six award paths in the JAR.

1.12.2 passed 45 standalone GameTests. Checked the centered Orange HUD, long names, the 13-node advancement tree and a guidebook unlock in-client.
