# Bento (Forge 1.20.1)

[About the development of this mod](#development-transparency)

## Supported versions

- [NeoForge 1.21.1 (Java 21)](https://github.com/Ayumi-svg/Bento/tree/main)
- [Forge 1.20.1 (Java 17)](https://github.com/Ayumi-svg/Bento/tree/forge-1.20.1)

Both versions are supported. Choose the branch matching your Minecraft version and mod loader.

## Forge 1.20.1 release

Install `build/libs/bento-forge-1.20.1-1.12.2.jar` on both client and server. Use Minecraft Java 1.20.1, Forge 47.4.10 and Java 17. Use a separate profile and a fresh 1.20.1 world. Back up existing worlds first. Opening a newer Minecraft save in 1.20.1 can cause permanent data loss.

This branch targets Forge only. The NeoForge 1.21.1 release is on the main branch. Use the same game, loader and mod versions across players.

**1.12.2 · Pumpkyy · GPL-3.0-only**

Run a cozy shop and restaurant. Customers walk in, buy from your shelves,
eat at your tables and pay in emeralds.

Works independently. For a shop economy with recurring bills, pair it with [Due Date](https://github.com/Ayumi-svg/Due-Date).

[Status](STATUS.md) · [Roadmap](ROADMAP.md) · [Changelog](CHANGELOG.md)

## Running a restaurant

![Menu editor](docs/menu-board.png)
![Food and drink catalogue](docs/browse.png)
![Serving counter](docs/kitchen.png)

1. Hang a **Menu Board** within 12 blocks of the register. Put chairs beside tables. Right-click the board and select **Browse** with the spyglass. Search by dish or mod, then click a food or drink to list it. Green tiles are already listed.
2. For a special variant, hold the exact dish in your main hand when opening the board and choose **Add held**. Listing takes no items. Waiters need a matching dish, including its components. Right-click a listed tile to remove it. **Shuffle** rearranges the display.
3. One board holds nine dishes. Place a second facing the same way beside it for eighteen. Each block saves nine entries. Removing a board removes its own listings. Separate boards in range contribute to the same selection.
4. Guests sit and read before ordering. Watch their order bubbles. A waiter collects a matching portion from the **Serving Counter** once prepared. You can also right-click a waiting guest with the dish yourself. Guests eat, pay at the table and linger. Editing the menu leaves current orders intact.

The counter holds eighteen stacks. Stocking it never advertises food. Use a crate or shelf for direct sales. Board prices are base prices. Shop level, cravings, tips and critics can change the payout.

Set **diningPatience** in the host's common config. Forgiving gives 210 seconds, Standard gives 120 and Demanding gives 75, before personality and rush adjustments. The clock starts when the guest orders.

**Upgrading** — Back up your world and update the server and all clients together. Existing counters keep their original nine slots. Check old boards after upgrading. Their last saved selection becomes a starting menu up to the board capacity. Extra listings can be added again through Browse.

## Getting started
1. Stand where your cashier will stand and place the **Cash Register**. Customers line up on the
   other side (the side with the green price screen).
2. Put **Display Shelves** for direct sales or a **Menu Board** for dining within 12 blocks.
3. For dining, place chairs beside tables and select dishes on the board. Add a **Serving Counter** for waiters.
4. During scheduled hours, customers walk in from 16-28 blocks away.

## Bento Guidebook

Craft a book and an apple together in any arrangement. Use it in the air to open seven illustrated chapters. It is also in the Bento creative tab.
The upper HUD names the nearest shop. Click the name tag in the register to rename it. Open Advancements and select the orange Bento book to see the twelve awards. Six track your equipment and six track shop milestones.

[Guidebook](docs/guide.png) · [Shop goals](docs/goals.png) · [Shop HUD](docs/shop-hud.png) · [Advancements](docs/advancements.png)

### Neighboring shops

Display shelves, market crates and pastry cases default to the nearest loaded register within 12 blocks along each horizontal axis and four vertically. Ties use block coordinates. Walls and floors do not determine ownership. The register that brings in a shopper handles their checkout. For two tills in one room, split the shelves between them.

1. Hold the guidebook, sneak and use your register.
2. Within 60 seconds, sneak and use the shelf. You must own both the selected register and any shop currently assigned to that shelf.
3. Repeat the same pair to restore automatic selection. With no selection, sneak-use a shelf to check its till. Sneak-use an ordinary block to clear your selection.

A manual link reserves stock while its register is unloaded. If the register position is loaded and empty, the shelf returns to automatic mode. Links control stock, not walking routes, restaurant seating, kitchen counters or menu boards.

### Milestones

Open Ledger and select Goals for the current shop. Online owners and team members receive vanilla advancements when the register is ticking. Progress stays with the register when packed. Previous earnings and customer totals carry over. The meal counter starts on upgrade and the peak star count starts at the current rating.

## Blocks

![Hearth furniture](docs/hearth.png)

[Register finishes](docs/registers.png) · [Side view](docs/register-side.png) · [Shelf backs](docs/shelf-back.png) · [Joined dining tables](docs/tables.png) · [Open and closed signs](docs/signs.png)

[See Sage](docs/sage.png) · [See Mulled Wine](docs/wine.png) · [Side-by-side shelves](docs/shelf.png) · [Creative tab icon](docs/guidebook.png)

Hearth pairs warm oak with terracotta and seafoam seats. Sage uses pale wood and eucalyptus green. Mulled Wine combines walnut, berry and dusty rose. All three registers have cream enamel and brass fittings.

All nine furnishings have three finishes. **Hearth** uses the original recipes. For **Sage**, use green dye. For **Mulled Wine**, use red dye. In the chair recipe, put the dye between the two sticks to make two chairs. For other furnishings, replace one wooden ingredient as shown in the recipe viewer. A packed register keeps its finish and till balance.

- **Cash Register**: the shop itself. Each register has its own stock assignments, queue, till and goals.
  Right-click: shop book (Overview, Staff, Team, Ledger, Hours). When a customer waits at the
  front and you have no cashier, right-click opens the checkout (Enter rings it up).
  Sneak + right-click always opens the shop book.
- **Display Shelf**: 6 slots. Each slot sells "N items for P emeralds".
  Green tag = fair, gold = pricey (fewer buyers), red = nobody buys. Click a tag
  to reset it to the fair price. Shift-click +/- to step by 5.
- **Serving Counter** holds prepared orders for waiters.
- **Dining Table + Dining Chair**: chairs next to a table become seats.
  Chairs turn to face a table automatically when placed next to one. Tables join up into one big
  table (shared top, legs only on the outer corners).
- **Market Crate** (produce stall) and **Pastry Case** (glass bakery case): sell exactly like shelves.
- **Menu Board** lists the dishes your guests can order.
- **Shop Sign**: OPEN / CLOSED. Flip it to open or close the shop; it follows the register too.
- Right-click a shelf, crate, case or counter while holding items to stock them straight in.
- The Serving Counter takes food, drinks, cakes, pies and feasts (Farmer's Delight etc.).

## Works with furniture mods
A seat holds one person: customers skip seats that are taken (they look for another free one), and
players can't sit on a seat a customer is using. Customers sit on any chair, stool or bench next to any table: Bento's own, or from other mods
(found by block name, e.g. "..._chair" next to "..._table"). Crafting/enchanting tables and other
workstations are ignored. Pack makers can fine-tune with block tags:
- `bento:seats`, `bento:tables`: add blocks that should count (pre-filled, optional entries for
  Handcrafted, Macaw's Furniture, Another Furniture and Refurbished Furniture)
- `bento:not_furniture`: exclude blocks that only look like furniture by name

## Price tags
- Green: about 85-100% of shoppers buy. Gold: still sells, to roughly 25-80% of shoppers
  (pricier = fewer). Red: almost nobody buys.
- Hover a tag to see the exact chance and the fair price. Click it to reset to fair.

## Growing your business (never stops)
After Stall, Shop (1,000), Bistro (5,000), Restaurant (15,000) and Famous (40,000) come Famous 2,
3, 4... forever (each needs 1.6x more lifetime earnings). Every level brings more customers at once
(up to `maxCustomersPerShop`, default 12), faster arrivals, richer wallets (+15% per level past
Famous), bigger baskets, more waiters and higher prices (+5% per level).

It also gets harder: customers are less patient (down to 60%), food critics show up more often, and
famous shops lose rating faster each day, so you have to keep service quick and shelves stocked.

Rough income of a well-stocked 3-star shop, per 7 in-game days: Stall ~1,100, Bistro ~2,800,
Famous ~6,300, Famous 3 ~14,000, Famous 6 ~30,000, still growing after that.

## Your shop is never lost
Breaking the register packs the whole shop into the item: till, level, stats, team, settings and
staff. Place it anywhere and your staff walk over to the new spot. The owner can select the name tag in
the shop header, enter up to 32 characters and press Enter or Save. Choose Default then Save to
restore the automatic name. You can still rename the register in an anvil.

## Playing together
Anyone who helps run an unlocked shop joins its team automatically. The owner can lock it to the
team, invite nearby players and remove members. The Team tab shows who rang up and collected what, five people per page.

For a private shop, set **Team only** first. The owner can use **Invite nearby** to immediately add all living non-spectator players within 10 blocks of the owner in the same dimension. No acceptance step is required. Invitees can collect emeralds. Check who is nearby first. Removing a player revokes register access while the lock is enabled. An unlocked shop allows them to join again.
Online teammates receive level-up messages. Each register closes at dawn on every schedule. Sleeping teammates see a grouped report on waking. Awake teammates get a 12-second side card after staff messages. Press **O** (or your assigned key) while it is visible or use the Ledger later. Rebind the shortcut under Controls → Bento. The Shift Cards settings control size, position and visibility. Turn Reports off to disable both wake popups and report cards. The Ledger keeps today and five completed days. Interrupted days show recorded totals only. A rewind keeps sales open until the next dawn, and skipped days incur no extra wages.

### Preview a report card

In a singleplayer test world with cheats enabled, turn on Reports, the HUD and Shift Cards. Run `/bento dev preview` in chat. Press O or your assigned shortcut to view the sample. Real notices take priority. The preview leaves the clock, till, saved reports and team untouched.

![Development preview](docs/report-preview.png)

![A four-star café with 74 emeralds net](docs/dawn-report.png)
![Two shops with a combined loss of 20 emeralds](docs/grouped-report.png)

## Feelings
Diners show how their meal went with a bubble: heart, smile, meh, angry, or a sweat drop when
they get impatient. While eating they lift the food to their mouth and chew. Happy customers do a
big bouncy hop. Reviews appear in the shop book.

## Customers
- Come during scheduled hours while the shop is open and a player is within 48 blocks.
- Shoppers visit 1-3 stocked shelves, then queue at the register.
- Diners sit, read the board, order a dish, eat and pay at the table.
  Serve them yourself by right-clicking them with the dish, or hire a waiter.
- Waiting too long lowers your star rating; quick service raises it.
  More stars = more customers with fuller wallets.

## Prices (works with any mod)
Every item gets a fair value from its recipes: raw materials have a base value, and anything
crafted, cooked or smithed is worth what went into it plus a bit for the work. Cooking adds the
most, dishes with many ingredients get up to double, and food is never worth less than how filling
it is. Potions are priced by their effects, enchanted gear and books by their enchantments (rarer
= pricier). Meals served at a table earn extra.

With the default `priceMultiplier = 3.0` (config/bento-common.toml): raw beef ~1, steak ~4
(meal 7), rabbit stew ~7 (meal 13), cake ~4.5, diamond 12, diamond pickaxe ~40, diamond
chestplate ~96, netherite sword ~196, elytra ~240, Strength II potion ~18, Mending book ~15.
Raise the multiplier if your pack has big things to buy; customer wallets scale with it.

**Food price boost:** an extra multiplier for food, drinks, cakes and meals only (default 1.0). Set it
to 2.0 and food sells for double while gear stays the same. Customers carry bigger wallets to match.

**Changing settings:** Mods menu -> Bento -> Config (or edit config/bento-common.toml). Prices update
the moment you save, no restart needed. In a modpack, ship your tuned config/bento-common.toml and
everyone gets your numbers.

Anything can be sold except emeralds, creative-only items (spawn eggs, command blocks, debug
stick...) and items in the `bento:unsellable` tag.

## Reputation and satisfaction

Click the register's **score and stars** badge or switch from **Sales** to **Service** in a daily report. Hover over the score to see the next milestone. Hover over a category to see how you can improve. The four marks below the number track quarter points. The change shown is the actual gain or loss after limits.

![Register reputation meter](docs/reputation-header.png)

![Service report with sample visits](docs/service.png)

**Satisfaction** measures today's visits. Happy includes delighted customers. Okay visits count toward the total, as do upset customers who leave empty-handed or give up waiting. One customer can affect multiple categories but counts as one outcome. With no visits, the bar stays empty.

**Reputation** carries across days. A new shop starts at 40. Stars unlock at 25, 50, 75 and 100. At 50 each reward unit gives half a point. At 75 it gives a quarter. Penalties keep their full weight. Once earned, the fifth star stays until you fall below 95. To regain it, reach 100 again.

| Service outcome | Effect before scaling |
| --- | --- |
| Happy purchase or satisfying non-critic meal | +1 |
| Satisfying meal in under 30 seconds, personal favorite, today's craving | +1 each |
| Correct till change | +1, or +2 within 12 seconds |
| Too much or too little change | −1 or −4, no sale reward |
| No matching goods or no affordable meal | −1 or −2 |
| Abandoned checkout line or food order | −4 or −5 |
| Premium critic meal under 40 seconds | +5 |
| Plain critic meal under 40 seconds | 0 |
| Critic meal at 40 seconds or later | −7 |
| Wages unpaid at dawn | −2 once per settlement |

Welcoming cashiers, friendly waiters and flowers near the till for satisfied florists can earn extra care points. A specialty shop can ignore an unrelated craving without a penalty. Quiet days have no automatic reputation decay. Skipped time does not multiply payroll penalties.

Existing scores survive upgrades. Older reports without service data retain their sales view. The upgrade day can have incomplete service history.

## Challenge
- **Shop levels** from lifetime earnings: Stall, Shop (300), Bistro (1,500), Restaurant (5,000),
  Famous (12,000). Higher levels bring more customers, fuller wallets and more waiter slots.
- **Today's craving**: one category sells for up to 40% more each day, and diners prefer it.
- **Demand fatigue**: selling the same item all day makes it less popular. Vary your stock.
- **Rush hour** around noon: customers come twice as fast and are less patient.
- **Food critics** (3+ stars, rare, with a star overhead): serve in under 40 seconds for triple pay. Only a premium dish earns praise.
- **Till game** (optional, toggle in the shop book): scan each item, then count back the change.
  Perfect and quick = tip and a heart. Too much = you lose the difference (they look puzzled).
  Too little = an angry customer and a worse rating.

## Waiter HUD
A little waiter in the corner shows the nearest shop: level, stars, till, shoppers, line, diners,
tables waiting for food, today's craving, and alerts like "Customer at the register!".
Toggle with **B** (rebind in Controls) or in the shop book. Corner is set in config/bento-client.toml.

## Staff (hired from the till, 8 emeralds)
- **Cashier** (teal cap, caramel vest): rings up the line. Max 1.
- **Waiter** (maroon vest, teal apron, bow tie): carries dishes from the counter to diners. 1 slot, more at Bistro and Famous.
- Wages: 2 emeralds per staff per day from the till. Unpaid staff go on break until paid.

## Building
Use a full JDK 21 for Gradle and install JDK 17 for the Minecraft toolchain. Run `./gradlew build` (Windows `gradlew.bat build`) -> build/libs/bento-forge-1.20.1-1.12.2.jar
`./gradlew runGameTestServer` runs the end-to-end shop tests.

## Release
Published by Pumpkyy. GPL-3.0-only. See LICENSE.

## Development Transparency

Hii everybody!! My name's Pumpkyy :> I'm a college student, and I **LOVE** both playing Minecraft and creating things for it.

I originally made these mods for my own gameplay :'> My bf and I play A LOT together, and I've always wanted our modpacks to have a bit more purpose, so we'll have more reason to keep playing and working towards things together. I looked around for mods with the mechanics I had in mind, but I couldn't quite find them :< so I thought, okay... I'll just try making my own, considering how powerful AI is these days (it's honestly scary T^T)

I wanna be really transparent about how I made them. I used AI (**mostly Astra 6.3**) for a big chunk of the coding and implementation. On my end, I worked on the GUIs, layered the SFX, planned out the gameplay mechanics, and spent so much time experimenting, testing, and tweaking little details until it felt right. It's really not a "one prompt and you're done" type of thing T^T

***UPDATE: im learning how to use blockbench now! (i think im pretty good at design, and i wanna use that skill instead of blindly relying on AI, i just need to get used to the interface of blockbench) I'll be remodeling and redesigning the assets myself, now that I have more free time before classes start this January, ngl blockbench is so fun, i wish i knew about this sooner. All of these new designs, along with some new mechanics will drop in the major 2.0.0+ update***

I'll NEVER say my work is on the same level as what mod studios do, I'll **forever be way below that**. Still, I didn't wanna publish something rushed that looks like zero effort went into it. 😭

I'm still learning, and I'm DEFINITELY NOT an experienced mod dev. Profit was never the main goal. I really just wanted something fun for me and my BF to play, and somewhere along the way I thought, "hmm, maybe other people would enjoy this too."

There'll probably be bugs and things that could be done better, but I genuinely wanna keep improving these mods. **Constructive feedback and suggestions are always welcome**, and I hope to learn a lot from the community along the way!

<p align="center">Lastly, tysm for being here and trying my little projects! Little by little, I wanna learn to do more of it myself, so I hope you'll stick around while I figure it out :'&gt; 🧡</p>
