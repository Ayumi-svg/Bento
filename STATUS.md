## Forge 1.20.1 backport

Fixed a crash that could occur when loading a world with mods that add custom item rarities. Bento now uses the Common base price for unfamiliar rarities when no other pricing rule applies. Vanilla pricing rules are unchanged.

Restored customer reactions and overhead speech on Forge, synchronized reaction timing with world time and adjusted the wardrobe portrait lighting.

Install `build/libs/bento-forge-1.20.1-1.12.3.jar` on both client and server. Use Minecraft Java 1.20.1, Forge 47.4.10 and Java 17. Use a separate profile and a fresh 1.20.1 world. Back up existing worlds first. Opening a newer Minecraft save in 1.20.1 can cause permanent data loss.

This branch targets Forge only. The NeoForge 1.21.1 release stays on its original branch. Use the same game, loader and mod versions across players.

Ported shops, restaurant service, pricing, customer interactions, reports, guidebook and advancements. Updated networking, inventory tags and shop saves for Forge.

Forge 47.4.10 verification passed all 45 server GameTests. Checked the guidebook and wardrobe at GUI scales 2 and 3 with all three mods installed.
