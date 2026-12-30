# Bento 1.12.3 for Forge 1.20.1

## 1.12.3 — Custom item rarities

Fixed a crash that could occur when loading a world with mods that add custom item rarities. Bento now uses the Common base price for unfamiliar rarities when no other pricing rule applies. Vanilla pricing rules are unchanged.

## Earlier Forge updates

Restored customer reactions and overhead speech on Forge, synchronized reaction timing with world time and adjusted the wardrobe portrait lighting.

Ported shops, restaurant service, pricing, customer interactions, reports, guidebook and advancements. Updated networking, inventory tags and shop saves for Forge.

# Development history

## 1.5.0
Supports optional Due Date 1.4.0 shop penalties. Wages due now fits in the till panel.

## 1.5.1 — Wardrobe

Press J in a world (rebind under Controls > Key Binds > Bento) or choose Mods > Bento > Config.
Cycle staff styles separately. Village and Classic switch the full customer collection.
The arrows preview each customer. Save applies the styles locally. Escape discards the preview.
More settings opens the standard NeoForge configuration from the Mods menu.
No separate pack is required. Disable earlier wardrobe packs to restore the original Classic textures.

## 1.5.2 — Wardrobe styling

The wardrobe now shares the shop register frame, inset panels, opening animation and buttons. Existing outfit choices carry over.

## 1.6.0 — Personalities

Right-click a customer, waiter or cashier with an empty main hand to inspect their profile.
Use Done or Escape to close. The shop keeps running. Hold the requested dish to serve it.
Sneak-use still sends a worker home if their register is gone.

The eight ordinary customer looks have distinct habits and an additional trait derived from
the NPC UUID. Changing Wardrobe settings does not change their behavior. Favorites come first
on shelves and carry extra weight on menus. Prices and budgets still apply. The Food Critic
keeps the original service challenge. Florists notice flowers and potted flowers within
three blocks horizontally and one below to two above the register.

Light-footed waiters move faster. Efficient cashiers check out faster and other waiters earn
one extra reputation point when handing over a dish. Staff keep their traits across reloads.
Use the same mod version on server and clients. No voice pack is needed.

## 1.6.1 — Profile readability

Draw the background once, separate role and trait cards, and show full long names and orders on hover.

## 1.6.2 — Menu board and staff

Install the same version on both clients and the server. Existing boards retain their footprint.
The menu scans nearby loaded counters every two seconds. It lists nine distinct dishes per page
at the counter's base prices. Extra pages rotate every six seconds. Identical stacks share an
entry, while item variants with different components retain separate icons.

Welcoming cashiers earn +1 reputation per completed sale. Efficient cashiers take 34 ticks
instead of 40. Waiters can be Friendly or Light-footed. Idle waiters can take short strolls
near their station. Staff nod and occasionally show a speech bubble on pickup, delivery or
payment. Existing villager sounds remain unchanged.

The profile distinguishes shoppers from diners. Eager applies to shopping, Generous to dining.
Customer traits are recalculated by visit type, so a returning NPC may show a different trait.

## 1.6.3 — Customer feedback and wide menus

Use the same version on the client and server. No additional mods are required.

Place two Menu Boards side by side at the same height, facing the same way.
Leave a gap before another board. The left board supplies the menu for both panels.
A single board shows nine dishes per page and a pair shows up to eighteen.
Right-click with an empty hand to turn the page. Sneak and right-click with empty hands
to shuffle. A single page shuffles on a normal click too. Pages still rotate every six
seconds. Shuffling changes only the display order. Removing one board restores the other.

Customers ask for their favorites, react to what they actually received, and leave with a
short bounce and mood particles. The register records their reactions. The critic still
pays triple for service in under 40 seconds, even when the dish itself gets a mixed review.
The critic prefers dishes worth at least one emerald at fair value before service markup.

Counters recognize standard food data, eating and drinking animations, common food and
drink tags, and placeable foods. Orders match the full item components. Counter service
removes one item per order, including its container. It does not simulate a player drinking
or return bottles. Keep reusable canteens off the menu. To exclude items from a pack,
use data/bento/tags/item/not_servable.json. To include custom foods that don't signal
standard consumption, use data/bento/tags/item/servable.json. For example:

    {"replace":false,"values":["example:iced_tea"]}

Replace the example ID with the actual registry ID. Exclusion and bento:unsellable
take priority. Legendary Survival Overhaul is optional and is not bundled.

## 1.6.4 — Shop chatter

Install the same version on both sides. Dialogue.java contains 48 groups with four ordinary
lines and one rare line each. The rare line rolls once in 32 eligible picks, with immediate
repeats suppressed. Clients share the same server-selected response. Longer remarks split
across two centered lines. Checkout reviews use the comment the customer actually said.

## 1.6.5 — Movement and dialogue timing

NPCs check walking progress every half second. They refresh a stalled path, try a jump
after one second and look for a safe landing after two seconds without horizontal progress.
Four consecutive failed path requests allow earlier recovery. Speech bubbles last up to
five seconds, including the pop and fade. A newer reaction can replace a previous line.

## 1.7.0 — Night Shift

Use matching versions on both client and server. Existing registers default to Day.
Sneak and right-click the register, then select Hours. Each register has its own schedule.
Day runs 6 am to 7 pm, Night runs 7 pm to 6 am, and 24 hr admits guests all day.
Custom lets you move opening and closing times in one-hour steps across midnight.
The gold and teal bar shows open hours starting at dawn. Use 24 hr for a full day.
Changes apply immediately. The top button or a shop sign pauses or resumes the schedule.
Auto means scheduled but currently outside hours. Closed means manually paused.

Lunch rush runs 11 am to 1:30 pm and midnight rush runs 11:30 pm to 1:30 am.
During a rush, new visitors arrive faster and have less patience. The existing nearby
player and stock requirements still apply. Sleeping skips those hours and their sales.

Closing stops admissions. Staff stay until existing customers are leaving. Staff then say
goodbye, take a few steps and disappear. The register saves their identity and calls
them back next shift. Their daily wage stays at two emeralds each, due at dawn even on
days off. No extra night surcharge. Unpaid workers still need their back pay.
The 24 hr setting keeps the team on duty through dawn.

Within 24 blocks, one employee at a time greets you or signs off from the closest shop.
The cards use your current Wardrobe uniforms. B toggles the waiter HUD and shift cards.

## 1.7.1 — HUD layout
Select HUD layout in the register Overview or press J and choose HUD layout in
the Wardrobe. The same editor is available from NeoForge's Bento settings.
Select the shop panel or shift cards, drag the preview, and use the slider for
40–150% size. Red outlines warn of overlap. Move controls to the top or bottom
if they cover a preview. Reset restores the selected panel. Done or Esc saves.
B toggles both overlays together without losing your individual settings.
Positions use a percentage of available screen space. Very large panels shrink
to fit. NeoForge's More settings still offers the underlying client options.

## 1.7.4 — Interface polish
The redesigned profile badge, shop statistics and staff list use more padding.
Bento buttons and shelf controls have soft hover sounds and fuller press sounds.
Moving a HUD panel plays a short double pop on release. Each group rotates
between three original synthesized sounds. In More settings, change the client
option menuPopVolume from 1 to 0 to mute them, or use a value in between.

## 1.7.5 — Keyboard feedback
Nine natural keyboard samples replace the synthesized menu pops. The game rotates
among three different takes per action at original pitch. The menuPopVolume option
still applies.

## 1.8.0 — Daily reports
Choose Ledger → Daily reports. Page one shows today's figures and estimated wages
for the current staff. Use the arrows for up to seven completed trading days.
The register keeps reports when moved. Existing shops start detailed tracking
when updated. A partially tracked day shows a dash for unavailable figures.

After sleeping through the night, the morning window groups loaded shops you
own or help run in the same dimension, highest earnings first. Use On wake to
toggle this per player. The window waits briefly for other menus to close.
Unloaded shops cannot process sales or send wake notifications. Missed days
are not filled with invented totals. The older seven-bar sales chart remains.

Earnings include tips and bonuses. Served counts completed sales and meals.
Net subtracts wages incurred at dawn and bills automatically withheld from sales.
It excludes stock costs, hiring, old wage debt, manual payments and withdrawals.
Best sellers are ranked by units, with one serving per meal. Hover for item details.

## 1.8.1 — Ratings and sounds
Daily reports show five stars. Gold stars reflect your shop's reputation.
Today updates live. Completed days retain their rating before the dawn adjustment.
Reports saved before 1.8.1 do not have historical ratings.

Open Sounds on the register Overview or press J and choose SFX.
Keyboard clicks and star pops each have a 0–200% slider. Changes are immediate
and saved on exit. Preview plays the combined sound. Keyboard presses have more
headroom at 100% to allow boosts. Minecraft's master volume still applies.

On shelves and market crates, Qty controls the bundle size. Price sets the
emerald cost of that bundle. Click the colored price tag to restore fair pricing.

## 1.8.2 — Daily report stars

The daily report now shows five tilted stars in an arch. Gold stars bounce in with the keyboard and pop sounds, and muted stars show the remaining levels. Hover over the stars for the exact rating or a shortened shop title for its full name. Existing ratings and sound settings are unchanged.

## 1.8.3 — Daily report reliability

All schedules share a dawn cutoff. Rewinding carries open totals forward. Skipping several days settles the recorded day once. The Ledger keeps five completed days plus today, trimming older snapshots on load. Interrupted days are labeled. Reports opens grouped results on waking or offers a quiet clickable chat link while awake. The existing morningReports setting controls both.

## 1.8.4 — Dawn report cards

Players who stay awake can see the closing rating and net emeralds in a side card. Press O to open the full report. Several shops share one card with a combined net. Staff messages get priority, and the chat link stays available after the card expires.

## 1.8.5 — Clearer report shortcut

The dawn card now says “Press O to open” using the current binding. Longer names get a shorter prompt. Unbound or exceptionally long bindings point to the chat link.

## 1.9.0 — Reputation and satisfaction

- Open Service from the register meter or a daily report. Review happy, neutral and upset visits, closing reputation, actual point changes and tips.
- Rewards slow at 50 and 75. Earn five stars at 100 and retain them down to 95. Quiet days no longer drain points.
- Correct change, quick meals, favorites, cravings and thoughtful service matter. Incorrect change and negative critic reviews no longer collect the normal sale bonus. Wage shortfalls affect the closing report.
- Keep existing scores and sales history. Older days with no service snapshot stay sales-only.

## 1.9.1 — Register header, team access and preview

- The compact score badge lifts and animates the stars on hover. Click it for the full Service ring.
- Invite nearby is owner-only and skips dead and spectating players. Team pages expose members beyond the first five rows.
- Use `/bento dev preview` in a cheats-enabled singleplayer test world to try the side card and its shortcut.

## 1.9.2 — Team and notification spacing

- Aligned the five stars with the right edge of the report shortcut.
- The Team tab moves both totals right when Remove buttons are unnecessary. Long player names and the owner label scale together.

## 1.9.3 — Quieter reports

Removed the report chat shortcut and its command. Open the side card with the assigned key or visit the Ledger later. Only `/bento dev preview` remains.

## 1.10.0 — Restaurant overhaul

Choose dishes on a searchable Menu Board, add exact held samples and pair boards for eighteen listings. Diners order before food is stocked. Waiters pick up matching dishes from the expanded counter, and the HUD flags missing meals. Guests take time to browse, eat and linger. Hosts can tune dining patience. Update both client and server for the new counter layout.

## 1.10.1 — Menu and inventory polish

Two illustrated rows explain how to list and serve dishes. Each of the nine block items has its own inventory centering and scale. Placed and held models are unchanged.

## 1.10.2 — Café textures

Repainted all nine items with 16×16 tiles. Honey wood, teal panels, coral upholstery and brass details replace the fine grain. Both sign states and the connected table pieces share the palette. Gameplay and inventory alignment are unchanged.

## 1.11.0 — Timber finishes

All nine furnishings come in Hearth, Sage and Mulled Wine. Existing shops keep their IDs and use Hearth. Chairs have plain wooden backs. Display shelves fit within one block, and the register and other furnishings have fewer overlapping faces.

The apple guidebook marks the creative tab. Each earned report star plays its own hit from the new recording.

## 1.11.1 — Furniture grain and menu spacing

Mapped the grain to the size of each wood face across all three finishes. Dining chairs have open slatted backs. The register keeps its signature shape. The creative tab book now renders at 87.5% scale, and Add held has extra space between its icon and text.

## 1.11.2 — Simple dining furniture

Tables have straight two-pixel legs and a flush wood border that follows exposed edges. Chairs have a single back rail and a flat seat. The counter, shelf, case, crate and menu board use simpler surfaces. Both sides of the shop sign have larger lettering. The register keeps its shape, and existing finish IDs and recipes still work.

## 1.11.3 — Café colors

Hearth now pairs apricot with toasted wood, Sage pairs mint with teal, and Mulled Wine pairs rose with plum. Each finish has its own board and sign colors. Soft highlights and shadows stay on the existing 16×16 surfaces. Table legs are three pixels wide, including their collision bounds.

Customer reactions now use bright, depth-tested sprite rendering. The sprite artwork and timing are unchanged.

## 1.11.4 — Mixed materials

Each finish pairs natural wood with colored panels and cream details. The register keeps its shape and gains an enamel casing, brass trim, a receipt slot and a small display badge. Table tops are three pixels thick. Their upper surface stays at the same height and the straight legs keep their three-pixel width.

## 1.11.5 — Register trim and shelf backs

Two small gold strokes replace the oversized register motif. The finish continues around the display housing. The back of each shelf now has a single framed panel matching its sides. Pumpkyy's new orange book design supplies the guidebook sprite and creative tab icon.

## 1.12.0 — The shopkeeper’s guide

- Craft a book with an apple for a six-chapter guide. The creative tab uses the same sprite.
- Open Ledger → Goals to track customers, meals, income and peak stars. Six Minecraft advancements use vanilla icons.
- Direct-sale stock belongs to one register. Use the guidebook to override proximity for neighboring shops.
- Subtle edge shading on the register display leaves the two gold strokes clear.

## 1.12.1 — Shop identity

- The nearest shop’s name appears above its tier and stars in the HUD.
- Seven guidebook chapters show Bento items and explain setup, prices, service and kitchen troubleshooting.
- The Bento tab opens on joining a world. The six existing achievement IDs stay intact.
- The apple guidebook fills a 16×16 item texture with standard inventory scaling.

## 1.12.2 — Shop setup

- Centered the name in the shop HUD. Added six equipment advancements for the book, till, retail collection, dining set, kitchen and sign. Each piece can be acquired separately.
