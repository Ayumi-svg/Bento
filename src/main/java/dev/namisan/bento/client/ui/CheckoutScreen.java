package dev.namisan.bento.client.ui;

import dev.namisan.bento.block.RegisterBlockEntity;
import dev.namisan.bento.net.BentoNet;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Ring up the customer at the front of the line.
 * Quick mode: one button. Game mode: scan every item, then count back the change.
 */
public class CheckoutScreen extends Screen {
    static final int W = 236, H = 214;
    private static final long PATIENCE_MS = 25000;
    private final BlockPos pos;
    private final CompoundTag data;
    private final boolean game;
    private final ListTag lines;
    private final boolean[] scanned;
    private final long[] scannedAt;
    private int scannedCount, change;
    private long openedAt, phaseAt;
    private int phase; // game: 0 scan, 1 change
    private int x0, y0;
    private final java.util.Deque<Integer> history = new java.util.ArrayDeque<>();

    public CheckoutScreen(BlockPos pos, CompoundTag data) {
        super(Component.literal("Checkout"));
        this.pos = pos;
        this.data = data;
        this.game = data.getBoolean("Game");
        this.lines = data.getList("Lines", Tag.TAG_COMPOUND);
        this.scanned = new boolean[lines.size()];
        this.scannedAt = new long[lines.size()];
        for (int i = 6; i < lines.size(); i++) { scanned[i] = true; scannedCount++; }
    }

    private int total() { return data.getInt("Total"); }
    private int cash() { return data.getInt("Cash"); }

    @Override
    protected void init() {
        if (openedAt == 0) { openedAt = Util.getMillis(); phaseAt = openedAt; }
        x0 = (width - W) / 2;
        y0 = (height - H) / 2;
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        int by = y0 + H - 32;
        if (!game) {
            CozyButton ring = new CozyButton(x0 + 12, by, W - 76, 22, Component.literal("Ring it up!"), CozyButton.Style.GOLD, () -> finish(""));
            ring.icon(new ItemStack(Items.EMERALD));
            addRenderableWidget(ring);
        } else if (phase == 0) {
            CozyButton next = new CozyButton(x0 + 12, by, W - 76, 22, Component.literal(scannedCount == lines.size() ? "Take payment" : "Scan every item..."),
                    CozyButton.Style.GOLD, () -> { phase = 1; phaseAt = Util.getMillis(); rebuild(); });
            next.active = scannedCount == lines.size();
            addRenderableWidget(next);
        } else {
            int cx = x0 + 14, cy = y0 + 118;
            int[] coins = {1, 5, 10};
            for (int i = 0; i < 3; i++) {
                int v = coins[i];
                CozyButton b = new CozyButton(cx + i * 44, cy, 40, 20, Component.literal("+" + v), CozyButton.Style.STEEL, () -> add(v));
                b.icon(new ItemStack(Items.EMERALD));
                addRenderableWidget(b);
            }
            addRenderableWidget(new CozyButton(cx + 136, cy, 46, 20, Component.literal("Undo"), CozyButton.Style.WOOD, this::undo));
            addRenderableWidget(new CozyButton(cx + 186, cy, 22, 20, Component.literal("0"), CozyButton.Style.CREAM, () -> { history.clear(); change = 0; }));
            CozyButton give = new CozyButton(x0 + 12, by, W - 76, 22, Component.literal("Give change"), CozyButton.Style.GOLD,
                    () -> finish("g:" + change + ":" + (Util.getMillis() - openedAt) / 1000));
            give.icon(new ItemStack(Items.EMERALD));
            addRenderableWidget(give);
        }
        addRenderableWidget(new CozyButton(x0 + W - 58, by, 46, 22, Component.literal("Later"), CozyButton.Style.WOOD, this::onClose));
    }

    private void add(int v) {
        change = Math.min(999, change + v);
        history.push(v);
        click(1.3f);
    }

    private void undo() {
        if (!history.isEmpty()) change -= history.pop();
        click(0.9f);
    }

    private void click(float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT.value(), pitch, 0.5f));
    }

    private void finish(String arg) {
        PacketDistributor.sendToServer(new BentoNet.ShopAction(pos, RegisterBlockEntity.A_RING_UP, arg));
        onClose();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (game && phase == 0) {
            for (int i = 0; i < Math.min(lines.size(), 6); i++) {
                int[] r = lineRect(i);
                if (!scanned[i] && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                    scanned[i] = true;
                    scannedAt[i] = Util.getMillis();
                    scannedCount++;
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), 1.6f + 0.1f * (scannedCount % 3), 0.6f));
                    if (scannedCount == lines.size()) rebuild();
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        if (!game && enter) { finish(""); return true; }
        if (game && phase == 0 && enter && scannedCount == lines.size()) { phase = 1; phaseAt = Util.getMillis(); rebuild(); return true; }
        if (game && phase == 0 && key == GLFW.GLFW_KEY_SPACE) {
            for (int i = 0; i < lines.size(); i++) if (!scanned[i]) { mouseClickedLine(i); break; }
            return true;
        }
        if (game && phase == 1) {
            if (enter) { finish("g:" + change + ":" + (Util.getMillis() - openedAt) / 1000); return true; }
            if (key == GLFW.GLFW_KEY_BACKSPACE) { change /= 10; history.clear(); click(0.9f); return true; }
        }
        return super.keyPressed(key, scan, mods);
    }

    private void mouseClickedLine(int i) {
        int[] r = lineRect(i);
        mouseClicked(r[0] + 1, r[1] + 1, 0);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (game && phase == 1 && c >= '0' && c <= '9') {
            change = Math.min(999, change * 10 + (c - '0'));
            history.clear();
            click(1.2f);
            return true;
        }
        return super.charTyped(c, mods);
    }

    private int[] lineRect(int i) {
        int rx = x0 + 12, ry = y0 + 40, rw = W - 24;
        if (game) {
            int col = i % 3, row = i / 3;
            int cw = (rw - 16) / 3;
            return new int[]{rx + 6 + col * (cw + 2), ry + 6 + row * 34, cw, 30};
        }
        return new int[]{rx + 4, ry + 4 + i * 18, rw - 8, 18};
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderTransparentBackground(g);
        g.pose().pushPose();
        Cozy.popIn(g, openedAt, x0 + W / 2, y0 + H / 2);
        Cozy.wood(g, x0, y0, W, H);
        Cozy.title(g, font, game ? (phase == 0 ? "Scan the basket" : "Count the change") : "Checkout", x0 + 12, y0 + 10);
        int behind = data.getInt("Queue") - 1;
        String q = behind > 0 ? behind + " more in line" : "last in line";
        Cozy.text(g, font, q, x0 + W - 12 - font.width(q), y0 + 10, Cozy.CREAM_LO);

        // patience bar
        if (game) {
            float left = 1f - Math.min(1f, (Util.getMillis() - openedAt) / (float) PATIENCE_MS);
            Cozy.well(g, x0 + 12, y0 + 24, W - 24, 8, Cozy.WOOD_DEEP);
            int fw = (int) ((W - 28) * left);
            if (fw > 0) Cozy.round(g, x0 + 14, y0 + 26, fw, 4, left > 0.5f ? Cozy.GREEN : left > 0.2f ? Cozy.GOLD : Cozy.RED);
        } else {
            Cozy.text(g, font, "Press Enter to ring up", x0 + 12, y0 + 24, Cozy.CREAM_LO);
        }

        int rx = x0 + 12, ry = y0 + 40, rw = W - 24, rh = H - 80;
        Cozy.card(g, rx, ry, rw, rh);
        if (!game) quickReceipt(g, rx, ry, rw, rh);
        else if (phase == 0) scanBoard(g, rx, ry, rw, rh, mx, my);
        else changeBoard(g, rx, ry, rw, rh);

        for (var r : renderables) r.render(g, mx, my, pt);
        g.pose().popPose();
    }

    private ItemStack stackOf(CompoundTag l) {
        ResourceLocation id = ResourceLocation.tryParse(l.getString("Item"));
        return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    private void quickReceipt(GuiGraphics g, int rx, int ry, int rw, int rh) {
        int y = ry + 6;
        for (int i = 0; i < Math.min(5, lines.size()); i++) {
            CompoundTag l = lines.getCompound(i);
            ItemStack s = stackOf(l);
            g.renderItem(s, rx + 6, y);
            String c = "x" + l.getInt("Count");
            String name = font.plainSubstrByWidth(s.getHoverName().getString(), rw - 40 - font.width(c));
            Cozy.text(g, font, name, rx + 26, y + 4, Cozy.TEXT);
            Cozy.text(g, font, c, rx + rw - 8 - font.width(c), y + 4, Cozy.TEXT_SOFT);
            y += 18;
        }
        if (lines.size() > 5) Cozy.text(g, font, "+" + (lines.size() - 5) + " more", rx + 26, y, Cozy.TEXT_SOFT);
        totalLine(g, rx, ry, rw, rh, String.valueOf(total()));
    }

    private void totalLine(GuiGraphics g, int rx, int ry, int rw, int rh, String total) {
        int ty = ry + rh - 18;
        for (int i = 0; i < rw - 12; i += 4) g.fill(rx + 6 + i, ty - 4, rx + 8 + i, ty - 3, Cozy.CREAM_LO);
        Cozy.text(g, font, "Total", rx + 8, ty + 2, Cozy.TEXT);
        g.renderItem(new ItemStack(Items.EMERALD), rx + rw - 24, ty - 3);
        Cozy.text(g, font, total, rx + rw - 28 - font.width(total), ty + 2, Cozy.TEXT);
    }

    private void scanBoard(GuiGraphics g, int rx, int ry, int rw, int rh, int mx, int my) {
        int running = 0;
        for (int i = 0; i < Math.min(lines.size(), 6); i++) {
            CompoundTag l = lines.getCompound(i);
            int[] r = lineRect(i);
            float t = scanned[i] ? (Util.getMillis() - scannedAt[i]) / 200f : 2;
            int dy = t < 1 ? (int) Math.round(-3 * Math.sin(t * Math.PI)) : 0;
            boolean hover = !scanned[i] && mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3];
            Cozy.round(g, r[0], r[1] + dy, r[2], r[3], scanned[i] ? Cozy.GREEN_HI : hover ? Cozy.GOLD_HI : Cozy.CREAM_LO);
            g.renderItem(stackOf(l), r[0] + 4, r[1] + 7 + dy);
            Cozy.text(g, font, "x" + l.getInt("Count"), r[0] + 22, r[1] + 5 + dy, Cozy.TEXT_SOFT);
            String p = scanned[i] ? String.valueOf(l.getInt("Price")) : "?";
            Cozy.text(g, font, p, r[0] + 22, r[1] + 17 + dy, Cozy.TEXT);
            if (scanned[i]) { Cozy.gem(g, r[0] + 24 + font.width(p), r[1] + 18 + dy); running += l.getInt("Price"); }
        }
        if (lines.size() > 6) Cozy.text(g, font, "+" + (lines.size() - 6) + " more (auto)", rx + 8, ry + 76, Cozy.TEXT_SOFT);
        String hint = scannedCount < lines.size() ? "Click each item (or Space) to scan" : "All scanned!";
        Cozy.text(g, font, hint, rx + 8, ry + rh - 32, scannedCount < lines.size() ? Cozy.TEXT_SOFT : Cozy.GREEN_LO);
        totalLine(g, rx, ry, rw, rh, scannedCount == lines.size() ? String.valueOf(total()) : String.valueOf(running));
    }

    private void changeBoard(GuiGraphics g, int rx, int ry, int rw, int rh) {
        Cozy.text(g, font, "Total", rx + 8, ry + 8, Cozy.TEXT_SOFT);
        Cozy.text(g, font, String.valueOf(total()), rx + 8, ry + 19, Cozy.TEXT);
        Cozy.gem(g, rx + 10 + font.width(String.valueOf(total())), ry + 20);
        Cozy.text(g, font, "They pay", rx + 64, ry + 8, Cozy.TEXT_SOFT);
        Cozy.text(g, font, String.valueOf(cash()), rx + 64, ry + 19, Cozy.TEXT);
        Cozy.gem(g, rx + 66 + font.width(String.valueOf(cash())), ry + 20);
        Cozy.text(g, font, "Change", rx + 146, ry + 8, Cozy.TEXT_SOFT);
        Cozy.well(g, rx + 146, ry + 17, 56, 20, Cozy.CREAM_HI);
        float t = (Util.getMillis() - phaseAt) / 220f;
        g.pose().pushPose();
        g.pose().translate(rx + 152, ry + 21, 0);
        float s = 1.6f;
        g.pose().scale(s, s, 1);
        Cozy.text(g, font, String.valueOf(change), 0, 0, Cozy.TEXT);
        g.pose().popPose();
        String tip = cash() == total() ? "Exact cash! Change is 0." : "Type the number or use the coins.";
        Cozy.text(g, font, font.plainSubstrByWidth(tip, rw - 16), rx + 8, ry + 48, t < 1 ? Cozy.GOLD_LO : Cozy.TEXT_SOFT);
    }

    @Override public boolean isPauseScreen() { return false; }
}
