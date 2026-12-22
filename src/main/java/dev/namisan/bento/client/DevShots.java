package dev.namisan.bento.client;

import dev.namisan.bento.Bento;
import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.block.*;
import dev.namisan.bento.client.ui.CheckoutScreen;
import dev.namisan.bento.client.ui.ShopScreen;
import dev.namisan.bento.entity.CustomerEntity;
import dev.namisan.bento.entity.StaffEntity;
import dev.namisan.bento.net.BentoNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.TickEvent.ClientTickEvent;

import java.util.List;

/** Developer-only: builds a demo shop and screenshots it. Runs only with -Dbento.devshots=true. */
@EventBusSubscriber(modid = Bento.MODID, value = Dist.CLIENT)
public final class DevShots {
    private static final boolean ON = Boolean.getBoolean("bento.devshots");
    private static final boolean CONFIG_ONLY = Boolean.getBoolean("bento.configshot");
    private static int stage, wait;
    private static BlockPos origin;
    private static int wait0;

    @SubscribeEvent
    static void tick(ClientTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        if (wait > 0) { wait--; return; }
        try { step(mc); } catch (Exception ex) { ex.printStackTrace(); mc.stop(); }
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "bento_" + name + ".png", mc.getMainRenderTarget(), c -> {});
    }

    private static BlockState f(BlockState s, Direction d) { return s.setValue(BlockStateProperties.HORIZONTAL_FACING, d); }

    private static void step(Minecraft mc) {
        switch (stage) {
            case 0 -> {
                if (mc.level != null) return;
                if (CONFIG_ONLY && mc.screen instanceof TitleScreen) {
                    var c = net.minecraftforge.fml.ModList.get().getModContainerById(Bento.MODID).get();
                    mc.setScreen(new WardrobeScreen(mc.screen,c));
                    wait = 20; stage = 200; return;
                }
                if (!(mc.screen instanceof TitleScreen)) { if (mc.screen != null && ++wait0 > 100) mc.setScreen(new TitleScreen()); return; }
                shot(mc, "00_title");
                var settings = new LevelSettings("bentoshots", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("bentoshots", settings, new WorldOptions(42L, false, false),
                        reg -> reg.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                stage = 1;
            }
            case 1 -> {
                if (mc.player == null || mc.getSingleplayerServer() == null) return;
                wait = 60;
                stage = 2;
            }
            case 2 -> {
                var server = mc.getSingleplayerServer();
                server.execute(() -> build(server.overworld(), server.getPlayerList().getPlayers().get(0)));
                mc.options.hideGui = true;
                wait = 200;
                stage = 3;
            }
            case 3 -> { mc.setScreen(null); look(mc, 0); wait = 20; stage = 4; }
            case 4 -> { org.slf4j.LoggerFactory.getLogger("bento-dbg").info("client sees {} / {}", mc.level.getBlockState(origin.above()), mc.level.getBlockEntity(origin.above()));
                shot(mc, "01_shop_wide"); look(mc, 4); wait = 20; stage = 5; }
            case 5 -> { shot(mc, "02_register_customer_side"); look(mc, 5); wait = 20; stage = 6; }
            case 6 -> { shot(mc, "03_register_cashier_side"); look(mc, 2); wait = 20; stage = 7;
                var server = mc.getSingleplayerServer();
                server.execute(() -> server.overworld().blockEvent(origin.offset(-7, 0, 0), BentoRegistry.REGISTER.get(), 1, 0)); }
            case 7 -> { shot(mc, "04_dining"); look(mc, 6); wait = 20; stage = 70; }
            case 70 -> { shot(mc, "04b_tables"); look(mc, 7); wait = 20; stage = 71; }
            case 71 -> { shot(mc, "04c_crate_case_sign"); look(mc, 8); wait = 40; stage = 72; }
            case 72 -> { shot(mc, "04d_menu_board");
                var server = mc.getSingleplayerServer();
                server.execute(() -> {
                    int k = 0;
                    for (var c : server.overworld().getEntitiesOfClass(CustomerEntity.class, new net.minecraft.world.phys.AABB(origin).inflate(20)))
                        c.emote(1 + (k++ % 5));
                });
                look(mc, 2); wait = 6; stage = 73; }
            case 73 -> { shot(mc, "04e_emotes"); look(mc, 9); wait = 30; stage = 74; }
            case 74 -> { shot(mc, "04f_board_east");
                var server = mc.getSingleplayerServer();
                server.execute(() -> {
                    for (var c : server.overworld().getEntitiesOfClass(CustomerEntity.class, new net.minecraft.world.phys.AABB(origin).inflate(20)))
                        if (c.waitingForFood()) c.serve(c.order().copy());
                });
                look(mc, 10); wait = 12; stage = 75; }
            case 75 -> { shot(mc, "04g_eating"); wait = 4; stage = 76; }
            case 76 -> { shot(mc, "04h_eating2"); look(mc, 0); mc.options.hideGui = false; wait = 160; stage = 8; }
            case 8 -> { shot(mc, "05_hud"); look(mc, 1); wait = 60; stage = 9; }
            case 9 -> { shot(mc, "06_hud_close");
                var server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                    if (server.overworld().getBlockEntity(origin.offset(0, 1, 0)) instanceof RegisterBlockEntity r) BentoNet.sendShop(p, r);
                });
                wait = 40; stage = 10; }
            case 10 -> { shot(mc, "10_ui_overview"); if (mc.screen instanceof ShopScreen s) s.setTab(1); wait = 30; stage = 11; }
            case 11 -> { shot(mc, "11_ui_staff"); if (mc.screen instanceof ShopScreen s) s.setTab(2); wait = 30; stage = 111; }
            case 111 -> { shot(mc, "11b_ui_team"); if (mc.screen instanceof ShopScreen s) s.setTab(3); wait = 30; stage = 12; }
            case 12 -> {
                shot(mc, "12_ui_ledger");
                CompoundTag d = new CompoundTag();
                ListTag lines = new ListTag();
                for (String[] it : new String[][]{{"minecraft:bread", "4", "2"}, {"minecraft:cooked_beef", "2", "2"}, {"minecraft:apple", "8", "2"}, {"minecraft:lantern", "1", "1"}}) {
                    CompoundTag l = new CompoundTag(); l.putString("Item", it[0]); l.putInt("Count", Integer.parseInt(it[1])); l.putInt("Price", Integer.parseInt(it[2])); lines.add(l);
                }
                d.put("Lines", lines); d.putInt("Total", 7); d.putInt("Queue", 3); d.putInt("Cash", 10); d.putBoolean("Game", true);
                mc.setScreen(new CheckoutScreen(origin.offset(0, 1, 0), d));
                wait = 20; stage = 13;
            }
            case 13 -> {
                mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE, 0, 0);
                mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE, 0, 0);
                wait = 12; stage = 14;
            }
            case 14 -> {
                shot(mc, "13_ui_game_scan");
                mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE, 0, 0);
                mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE, 0, 0);
                mc.screen.keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0);
                mc.screen.charTyped('3', 0);
                wait = 20; stage = 15;
            }
            case 15 -> {
                shot(mc, "14_ui_game_change");
                mc.setScreen(null);
                var server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                    BlockPos sp = origin.offset(-3, 0, 3);
                    p.teleportTo(sp.getX() + 0.5, sp.getY(), sp.getZ() - 2.5);
                    if (server.overworld().getBlockEntity(sp) instanceof ShelfBlockEntity sh) net.minecraftforge.network.NetworkHooks.openScreen(p,sh,sp);
                });
                wait = 40; stage = 16;
            }
            case 16 -> { shot(mc, "15_ui_shelf"); wait = 10; stage = 17; }
            case 17 -> { System.out.println("BENTO_DEVSHOTS_DONE"); mc.stop(); stage = 99; }
            case 200 -> { shot(mc, "90_config"); 
                for (var w : mc.screen.children())
                    if (w instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().contains("Economy")) { b.onPress(); break; }
                wait = 20; stage = 201; }
            case 201 -> { shot(mc, "91_config_economy"); System.out.println("BENTO_DEVSHOTS_DONE"); mc.stop(); stage = 99; }
            default -> {}
        }
    }

    /** Camera presets around the demo shop. */
    private static void look(Minecraft mc, int i) {
        var server = mc.getSingleplayerServer();
        double[][] cam = {
                {1.5, 4.5, -8.5, 10, 24},    // wide, from the street side
                {0.5, 1.6, -3.4, 0, 8},      // close on cashier + queue
                {5.0, 2.6, -1.8, 0, 26},     // dining corner
                {-4.0, 1.5, 0.6, 0, 6},      // shelves
                {-6.5, 1.3, 2.2, 160, 30},   // lone register from the customer side (south)
                {-7.5, 1.4, -1.3, -20, 34},  // lone register from the cashier side (north)
                {7.0, 3.6, -7.0, 20, 32},    // tables: long + 2x2
                {-4.5, 1.9, -6.6, 0, 18},    // crate, case, sign
                {4.5, 1.9, 0.5, 180, 5},     // menu board on the wall
                {12.8, 1.9, 5.6, 60, 8},     // east-facing board, from an angle
                {7.6, 2.0, 3.5, 100, 30}      // diners eating, close
        };
        double[] c = cam[i];
        server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayers().get(0);
            p.teleportTo(server.overworld(), origin.getX() + c[0], origin.getY() + c[1], origin.getZ() + c[2], (float) c[3], (float) c[4]);
        });
    }

    private static void build(ServerLevel l, ServerPlayer p) {
        l.setDayTime(3000);
        l.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, l.getServer());
        l.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, l.getServer());
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        origin = p.blockPosition().offset(0, 0, 8);
        // floor
        for (int x = -7; x <= 9; x++) for (int z = -5; z <= 7; z++) l.setBlockAndUpdate(origin.offset(x, -1, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
        // register on a counter, facing the street (north = -z)
        l.setBlockAndUpdate(origin, f(BentoRegistry.COUNTER.get().defaultBlockState(), Direction.NORTH));
        l.setBlockAndUpdate(origin.offset(0, 1, 0), f(BentoRegistry.REGISTER.get().defaultBlockState(), Direction.NORTH));
        l.setBlockAndUpdate(origin.offset(1, 0, 0), f(BentoRegistry.COUNTER.get().defaultBlockState(), Direction.NORTH));
        l.setBlockAndUpdate(origin.offset(-1, 0, 0), f(BentoRegistry.COUNTER.get().defaultBlockState(), Direction.NORTH));
        // a lone register on the floor, for close-ups
        l.setBlockAndUpdate(origin.offset(-7, 0, 0), f(BentoRegistry.REGISTER.get().defaultBlockState(), Direction.NORTH));
        // shelves
        Object[][] stock = {{Items.BREAD, 20}, {Items.APPLE, 12}, {Items.TORCH, 64}, {Items.LANTERN, 4}, {Items.COOKIE, 32}, {Items.HONEY_BOTTLE, 6}};
        for (int k = 0; k < 3; k++) {
            BlockPos sp = origin.offset(-3 - k, 0, 3);
            l.setBlockAndUpdate(sp, f(BentoRegistry.SHELF.get().defaultBlockState(), Direction.NORTH));
            if (l.getBlockEntity(sp) instanceof ShelfBlockEntity sh)
                for (int i = 0; i < 6; i++) {
                    Object[] s = stock[(i + k) % stock.length];
                    sh.setItem(i, new ItemStack((net.minecraft.world.item.Item) s[0], (int) s[1]));
                }
        }
        // kitchen pass with food
        BlockPos cp = origin.offset(4, 0, -2);
        l.setBlockAndUpdate(cp, f(BentoRegistry.COUNTER.get().defaultBlockState(), Direction.NORTH));
        if (l.getBlockEntity(cp) instanceof CounterBlockEntity c) {
            c.setItem(0, new ItemStack(Items.COOKED_BEEF, 8));
            c.setItem(1, new ItemStack(Items.MUSHROOM_STEW, 1));
            c.setItem(2, new ItemStack(Items.BAKED_POTATO, 8));
            c.setItem(3, new ItemStack(Items.PUMPKIN_PIE, 4));
        }
        // dining: two tables, chairs facing them
        for (int t = 0; t < 3; t++) l.setBlockAndUpdate(origin.offset(5, 0, 2 + t), BentoRegistry.TABLE.get().defaultBlockState());
        for (int t = 0; t < 3; t++) {
            l.setBlockAndUpdate(origin.offset(6, 0, 2 + t), f(BentoRegistry.CHAIR.get().defaultBlockState(), Direction.WEST));
            l.setBlockAndUpdate(origin.offset(4, 0, 2 + t), f(BentoRegistry.CHAIR.get().defaultBlockState(), Direction.EAST));
        }
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) l.setBlockAndUpdate(origin.offset(8 + a, 0, -3 + b), BentoRegistry.TABLE.get().defaultBlockState());
        // other shop pieces
        l.setBlockAndUpdate(origin.offset(-6, 0, -3), f(BentoRegistry.CRATE.get().defaultBlockState(), Direction.NORTH));
        l.setBlockAndUpdate(origin.offset(-4, 0, -3), f(BentoRegistry.CASE.get().defaultBlockState(), Direction.NORTH));
        l.setBlockAndUpdate(origin.offset(-2, 0, -4), f(BentoRegistry.SIGN.get().defaultBlockState(), Direction.NORTH));
        for (int y = 0; y < 3; y++) for (int x = 2; x <= 6; x++) l.setBlockAndUpdate(origin.offset(x, y, -4), Blocks.SPRUCE_PLANKS.defaultBlockState());
        l.setBlockAndUpdate(origin.offset(4, 1, -3), f(BentoRegistry.MENU_BOARD.get().defaultBlockState(), Direction.SOUTH));
        if(l.getBlockEntity(origin.offset(4,1,-3)) instanceof MenuBoardBlockEntity menu)
            for(var item:java.util.List.of(Items.COOKED_BEEF,Items.MUSHROOM_STEW,Items.BAKED_POTATO,Items.PUMPKIN_PIE)) menu.addDish(new ItemStack(item));
        // a second board on the side of a pillar, facing east (like the bug report)
        l.setBlockAndUpdate(origin.offset(9, 0, 4), Blocks.SPRUCE_PLANKS.defaultBlockState());
        l.setBlockAndUpdate(origin.offset(9, 1, 4), Blocks.SPRUCE_PLANKS.defaultBlockState());
        l.setBlockAndUpdate(origin.offset(10, 1, 4), f(BentoRegistry.MENU_BOARD.get().defaultBlockState(), Direction.EAST));
        Object[][] produce = {{Items.APPLE, 20}, {Items.CARROT, 32}, {Items.POTATO, 24}, {Items.MELON_SLICE, 16}, {Items.PUMPKIN, 4}, {Items.SWEET_BERRIES, 30}};
        if (l.getBlockEntity(origin.offset(-6, 0, -3)) instanceof ShelfBlockEntity cr) for (int i = 0; i < 6; i++) cr.setItem(i, new ItemStack((net.minecraft.world.item.Item) produce[i][0], (int) produce[i][1]));
        Object[][] pastry = {{Items.CAKE, 1}, {Items.PUMPKIN_PIE, 6}, {Items.COOKIE, 32}, {Items.BREAD, 12}, {Items.HONEY_BOTTLE, 4}, {Items.GLOW_BERRIES, 16}};
        if (l.getBlockEntity(origin.offset(-4, 0, -3)) instanceof ShelfBlockEntity pc) for (int i = 0; i < 6; i++) pc.setItem(i, new ItemStack((net.minecraft.world.item.Item) pastry[i][0], (int) pastry[i][1]));
        if (!(l.getBlockEntity(origin.offset(0, 1, 0)) instanceof RegisterBlockEntity r)) return;
        r.setOwner(p);
        r.shopName = "Pumpkyy Café";
        r.members.put(java.util.UUID.randomUUID(), "Bento Crew");
        r.reviews.add("Steak - Such a fine dish!");
        r.scan(l);
        r.till = 80;
        r.today = 23;
        r.history[0] = 41; r.history[1] = 35; r.history[2] = 18; r.history[3] = 27; r.history[4] = 9; r.history[5] = 12;
        r.lifetime = 412;
        r.served = 87;
        r.todayItems.put("minecraft:bread", 14); r.todayItems.put("minecraft:cooked_beef", 6); r.todayItems.put("minecraft:torch", 32);
        r.addEvent("A diner enjoyed Steak and paid 4 (with a tip!).");
        r.action(p, RegisterBlockEntity.A_HIRE_CASHIER, "");
        r.action(p, RegisterBlockEntity.A_HIRE_WAITER, "");
        // customers
        for (int i = 0; i < 4; i++) {
            CustomerEntity c = BentoRegistry.CUSTOMER.get().create(l);
            BlockPos at = origin.offset(-2 + i, 0, 6);
            c.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            c.setLook(i * 2 + 1);
            if (i < 2) {
                BlockPos chair = origin.offset(i == 0 ? 6 : 4, 0, 2 + i);
                c.setup(r.getBlockPos(), CustomerEntity.Kind.DINER, List.of(), chair, 30);
                l.addFreshEntity(c);
                r.track(c, chair);
            } else {
                c.setup(r.getBlockPos(), CustomerEntity.Kind.SHOPPER, List.of(origin.offset(-3 - i + 2, 0, 3)), null, 30);
                l.addFreshEntity(c);
                r.track(c, null);
            }
        }
    }

    private DevShots() {}
}
