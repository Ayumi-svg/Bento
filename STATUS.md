# Bento 1.8.2 • Pre-release

The current report has five animated stars and sound sliders. ShopReports keeps seven finished days and a live page. RegisterBlockEntity.alignDay advances only when the absolute world day increases. New-day packets require one day of progress and arrival within 1,200 ticks of dawn. ReportScreen also checks recent sleep and On wake. Repeated time resets may prevent a new report. Creative is allowed.

Next proposed update is report reliability. Start with block/ShopReports, block/RegisterBlockEntity, client/ui/ReportScreen and client/ClientTicks under src/main/java/dev/namisan/bento. Preserve the existing artwork and SFX. See ROADMAP.md for acceptance cases.

Due Date is optional. The auxiliary art-generators folder is separate from the game build. For ent_preview.py set VILLAGER_TEXTURE to your local villager texture.

Import verification: all 32 standalone GameTests passed. The JAR was rebuilt after correcting the license version heading.
