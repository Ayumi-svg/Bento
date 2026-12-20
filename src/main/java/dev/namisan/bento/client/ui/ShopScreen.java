package dev.namisan.bento.client.ui;

import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.block.RegisterBlockEntity;
import dev.namisan.bento.net.BentoNet;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** The register's shop book: Overview, Staff and Ledger tabs. */
public class ShopScreen extends Screen {
    static final int W = 300, H = 214;
    private final BlockPos pos;
    private CompoundTag data;
    private int tab, teamPage;
    private boolean badgeHover;
    private long badgeSince;
    private long openedAt;
    private long tabAt;
    private int x0, y0;

    public ShopScreen(BlockPos pos, CompoundTag data) {
        super(Component.literal("Bento Shop"));
        this.pos = pos;
        this.data = data;
    }

    public BlockPos pos() { return pos; }
    public void setTab(int t) { tab = t; tabAt = 0; rebuild(); }

    public void update(CompoundTag d) {
        data = d;
        rebuild();
    }

    private void send(int action, String arg) {
        PacketDistributor.sendToServer(new BentoNet.ShopAction(pos, action, arg));
    }

    @Override
    protected void init() {
        openedAt = openedAt == 0 ? Util.getMillis() : openedAt;
        rebuild();
    }

    private void rebuild() {
        clearWidgets();
        x0 = (width - W) / 2;
        y0 = (height - H) / 2;
        boolean open = data.getBoolean("Open");
        CozyButton toggle = new CozyButton(x0 + W - 70, y0 + 9, 60, 18, Component.literal(open ? (data.getBoolean("Trading") ? "Open" : "Auto") : "Closed"),
                open ? (data.getBoolean("Trading") ? CozyButton.Style.GREEN : CozyButton.Style.STEEL) : CozyButton.Style.RED, () -> send(RegisterBlockEntity.A_TOGGLE_OPEN, ""));
        addRenderableWidget(toggle);
        if(data.getBoolean("CanRename")) {
            CozyButton rename=new CozyButton(x0+132,y0+9,18,18,Component.empty(),
                CozyButton.Style.TAB,()->minecraft.setScreen(new RenameScreen(this,data.getString("CustomName"),
                    name->send(RegisterBlockEntity.A_RENAME,name))));
            rename.icon(new ItemStack(Items.NAME_TAG));
            rename.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Rename shop")));
            addRenderableWidget(rename);
        }
        String[] tabs = {"Overview", "Staff", "Team", "Ledger","Hours"};
        ItemStack[] icons = {new ItemStack(BentoRegistry.REGISTER.get()), new ItemStack(Items.NAME_TAG), new ItemStack(Items.CAKE), new ItemStack(Items.WRITABLE_BOOK),new ItemStack(Items.CLOCK)};
        for (int i = 0; i < tabs.length; i++) {
            final int t = i;
            CozyButton b = new CozyButton(x0 + 10 + i * 56, y0 + 34, 53, 18, Component.literal(tabs[i]), CozyButton.Style.TAB, () -> { tab = t; tabAt = Util.getMillis(); rebuild(); });
            if (font.width(tabs[i])+18<=53) b.icon(icons[i]);
            b.selected = tab == i;
            addRenderableWidget(b);
        }
        int cx = x0 + 10, cy = y0 + 58;
        if(tab==3) addRenderableWidget(new CozyButton(cx+91,cy+1,66,15,Component.literal("Goals"),
            CozyButton.Style.GOLD,()->minecraft.setScreen(new GuideScreen(this,data))).icon(new ItemStack(Items.GOLD_INGOT)));
        if(tab==3 && !data.getList("Reports",Tag.TAG_COMPOUND).isEmpty())
            addRenderableWidget(new CozyButton(cx+170,cy+126,104,18,Component.literal("Daily reports"),
                CozyButton.Style.GREEN,()->minecraft.setScreen(new ReportScreen(this,data.getList("Reports",Tag.TAG_COMPOUND))))
                .icon(new ItemStack(Items.WRITABLE_BOOK)));
        if (tab == 4) hoursButtons(cx,cy);
        if (tab == 0) {
            CozyButton collect = new CozyButton(cx + 8, cy + 62, 104, 18, Component.literal("Collect"), CozyButton.Style.GOLD, () -> send(RegisterBlockEntity.A_COLLECT, ""));
            collect.icon(new ItemStack(Items.EMERALD));
            collect.active = data.getInt("Till") > 0;
            addRenderableWidget(collect);
            boolean gameOn = data.getBoolean("Game");
            addRenderableWidget(new CozyButton(cx + 8, cy + 86, 104, 14, Component.literal("Till game: " + (gameOn ? "On" : "Off")),
                    gameOn ? CozyButton.Style.GREEN : CozyButton.Style.CREAM, () -> send(RegisterBlockEntity.A_TOGGLE_GAME, "")));
            addRenderableWidget(new CozyButton(cx+8,cy+102,50,14,Component.literal("HUD"),
                    CozyButton.Style.STEEL, () -> minecraft.setScreen(new HudEditor(this))));
            addRenderableWidget(new CozyButton(cx+62,cy+102,50,14,Component.literal("Sounds"),
                CozyButton.Style.STEEL,()->minecraft.setScreen(new SoundScreen(this))));
        } else if (tab == 2) {
            boolean owner = data.getBoolean("IsOwner");
            CozyButton inv = new CozyButton(cx + 8, cy + 4, 120, 18, Component.literal("Invite nearby"), CozyButton.Style.GREEN, () -> send(RegisterBlockEntity.A_INVITE, ""));
            inv.icon(new ItemStack(Items.NAME_TAG));
            inv.active=owner;
            inv.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(
                owner?"Add all nearby players within 10 blocks":"Only the owner can invite players")));
            addRenderableWidget(inv);
            boolean locked = data.getBoolean("Locked");
            CozyButton lock = new CozyButton(cx + 136, cy + 4, 136, 18, Component.literal(locked ? "Team only" : "Anyone can help"),
                    locked ? CozyButton.Style.STEEL : CozyButton.Style.CREAM, () -> send(RegisterBlockEntity.A_TOGGLE_LOCK, ""));
            lock.active = owner;
            addRenderableWidget(lock);
            ListTag mem = data.getList("Members", Tag.TAG_COMPOUND);
            int last=Math.max(0,(mem.size()-1)/5);
            teamPage=Math.min(teamPage,last);
            if(last>0) {
                addRenderableWidget(new CozyButton(cx+199,cy+128,18,15,Component.literal("<"),CozyButton.Style.WOOD,
                    ()->{ teamPage--; rebuild(); })).active=teamPage>0;
                addRenderableWidget(new CozyButton(cx+254,cy+128,18,15,Component.literal(">"),CozyButton.Style.WOOD,
                    ()->{ teamPage++; rebuild(); })).active=teamPage<last;
            }
            for (int i = 0; i < Math.min(5, mem.size()-teamPage*5) && owner; i++) {
                CompoundTag m = mem.getCompound(teamPage*5+i);
                if (m.getBoolean("Owner")) continue;
                String id = m.getString("Id");
                addRenderableWidget(new CozyButton(x0 + W - 66, cy + 44 + i * 16, 44, 13, Component.literal("Remove"), CozyButton.Style.RED, () -> send(RegisterBlockEntity.A_REMOVE_MEMBER, id)));
            }
        } else if (tab == 1) {
            int till = data.getInt("Till");
            boolean hasCashier = false;
            int waiters = 0;
            for (Tag t : data.getList("Staff", Tag.TAG_COMPOUND)) {
                int r = ((CompoundTag) t).getInt("Role");
                if (r == 0) hasCashier = true; else if (r == 1) waiters++;
            }
            CozyButton hc = new CozyButton(cx + 12, cy + 34, 116, 18, Component.literal("Hire  (" + RegisterBlockEntity.HIRE_COST + ")"), CozyButton.Style.GOLD, () -> send(RegisterBlockEntity.A_HIRE_CASHIER, ""));
            hc.icon(new ItemStack(Items.EMERALD));
            hc.active = !hasCashier && till >= RegisterBlockEntity.HIRE_COST;
            addRenderableWidget(hc);
            CozyButton hw = new CozyButton(cx + 148, cy + 34, 116, 18, Component.literal("Hire  (" + RegisterBlockEntity.HIRE_COST + ")"), CozyButton.Style.GOLD, () -> send(RegisterBlockEntity.A_HIRE_WAITER, ""));
            hw.icon(new ItemStack(Items.EMERALD));
            hw.active = waiters < Math.max(1, data.getInt("MaxWaiters")) && till >= RegisterBlockEntity.HIRE_COST;
            addRenderableWidget(hw);
            ListTag staff = data.getList("Staff", Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(4, staff.size()) && tab == 1; i++) {
                String id = staff.getCompound(i).getString("Id");
                addRenderableWidget(new CozyButton(x0 + W - 66, cy + 76 + i * 17, 44, 13, Component.literal("Let go"), CozyButton.Style.RED, () -> send(RegisterBlockEntity.A_FIRE, id)));
            }
        }
    }

    private void drawServiceBadge(GuiGraphics g,int mx,int my) {
        boolean over=overService(mx,my);
        long now=Util.getMillis();
        if(over!=badgeHover) { badgeHover=over; badgeSince=now; }
        UiPops.hover(x0+155,y0+8,over);
        float t=Math.clamp((now-badgeSince)/220f,0f,1f);
        float lift=over?Cozy.easeOutBack(t):1-t;
        g.pose().pushPose();
        g.pose().translate(x0+190,y0+18-lift,0);
        float scale=1+.045f*lift;
        g.pose().scale(scale,scale,1);
        Cozy.round(g,-35,-9,70,20,Cozy.WOOD_DEEP);
        Cozy.round(g,-35,-10,70,19,Cozy.blend(Cozy.WOOD_LO,Cozy.TEAL,Math.min(1,lift)));
        Cozy.round(g,-33,-8,19,15,Cozy.CREAM_HI);
        Cozy.center(g,font,""+data.getInt("Score"),-23,-4,Cozy.TEXT);
        for(int i=0;i<5;i++) {
            float wave=over?Math.clamp((now-badgeSince-i*55)/200f,0f,1f):0;
            Cozy.star(g,-11+i*9,-4-Math.round(3*(float)Math.sin(wave*Math.PI)),i<data.getInt("Stars"));
        }
        g.pose().popPose();
    }

    private boolean overService(double mx,double my) {
        return mx>=x0+155 && mx<x0+225 && my>=y0+8 && my<y0+28;
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        if(button==0 && overService(mx,my)) {
            var pages=data.getList("Reports",Tag.TAG_COMPOUND);
            if(!pages.isEmpty()) {
                UiPops.press();
                minecraft.setScreen(new ReportScreen(this,pages).servicePage());
                return true;
            }
        }
        return super.mouseClicked(mx,my,button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderTransparentBackground(g);
        g.pose().pushPose();
        Cozy.popIn(g, openedAt, x0 + W / 2, y0 + H / 2);
        Cozy.wood(g, x0, y0, W, H);
        // header
        g.pose().pushPose();
        g.pose().translate(x0 + 10, y0 + 9, 0);
        g.renderItem(new ItemStack(BentoRegistry.REGISTER.get()), 0, 0);
        g.pose().popPose();
        Cozy.title(g, font, clip(data.getString("Name").isEmpty() ? "Bento Shop" : data.getString("Name"), data.getBoolean("CanRename") ? 98 : 120), x0 + 30, y0 + 10);
        String owner = data.getString("Owner");
        String level = data.getString("LevelName");
        String sub = level + (owner.isEmpty() ? "" : " - " + owner);
        Cozy.text(g, font, clip(sub, data.getBoolean("CanRename") ? 98 : 120), x0 + 30, y0 + 21, Cozy.CREAM_LO);
        drawServiceBadge(g,mx,my);
        // body card
        Cozy.card(g, x0 + 8, y0 + 54, W - 16, H - 62);
        float slide = Math.min(1f, (Util.getMillis() - tabAt) / 160f);
        g.pose().pushPose();
        g.pose().translate(0, (1 - Cozy.easeOutBack(slide)) * 6, 0);
        switch (tab) {
            case 0 -> overview(g);
            case 1 -> staff(g);
            case 2 -> team(g);
            case 4 -> hours(g);
            default -> ledger(g, mx, my);
        }
        g.pose().popPose();
        for (var r : renderables) r.render(g, mx, my, pt);
        g.pose().popPose();
        if(overService(mx,my))
            g.renderTooltip(font,Component.literal("Service • "+ServiceView.goal(data.getInt("Score"),data.getInt("Stars"))+" • Click to view"),mx,my);
        if(mx>=x0+29 && mx<x0+(data.getBoolean("CanRename")?132:152) && my>=y0+7 && my<y0+30)
            g.renderTooltip(font,Component.literal(my<y0+19 ? data.getString("Name") : sub),mx,my);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {}

    private void overview(GuiGraphics g) {
        int cx = x0 + 10, cy = y0 + 58;
        // till
        Cozy.well(g, cx + 6, cy + 4, 108, 54, Cozy.CREAM_LO);
        Cozy.text(g, font, "Till", cx + 12, cy + 9, Cozy.TEXT_SOFT);
        g.renderItem(new ItemStack(Items.EMERALD), cx + 12, cy + 20);
        g.pose().pushPose();
        g.pose().translate(cx + 32, cy + 22, 0);
        float tillFit=Math.min(2f,76f/Math.max(1,font.width(String.valueOf(data.getInt("Till")))));
        g.pose().scale(tillFit,tillFit,1);
        Cozy.text(g, font, String.valueOf(data.getInt("Till")), 0, 0, Cozy.TEXT);
        g.pose().popPose();
        amount(g,"Today: +"+data.getInt("Today"),cx+12,cy+44,96,Cozy.TEXT_SOFT);
        int owed = data.getInt("Owed");
        if (owed > 0) {
            String text = "Wages due: " + owed;
            if (font.width(text) > 72) text = "Due: " + owed;
            float scale = Math.min(1f, 72f / Math.max(1, font.width(text)));
            g.pose().pushPose();
            g.pose().translate(cx + 109 - font.width(text) * scale, cy + 9, 0);
            g.pose().scale(scale, scale, 1);
            Cozy.text(g, font, text, 0, 0, Cozy.RED_LO);
            g.pose().popPose();
        }


        // right now
        int rx = cx + 124, rw = x0 + W - 14 - rx;
        Cozy.text(g, font, "Right now", rx, cy + 6, Cozy.TEXT);
        Cozy.text(g,font,clip(data.getString("ShiftStatus"),rw),rx,cy+17,
            data.getBoolean("Trading") ? Cozy.GREEN_LO : Cozy.TEXT_SOFT);
        row(g, rx, rw, cy + 30, new ItemStack(Items.BUNDLE), "Shopping", data.getInt("Shoppers"));
        row(g, rx, rw, cy + 44, new ItemStack(BentoRegistry.REGISTER.get()), "In line", data.getInt("Queue"));
        row(g, rx, rw, cy + 58, new ItemStack(BentoRegistry.CHAIR.get()), "Dining", data.getInt("Diners"));
        row(g, rx, rw, cy + 72, new ItemStack(Items.BOWL), "Waiting for food", data.getInt("WaitingFood"));
        String hot = data.getString("Hot");
        if (!hot.isEmpty()) {
            Cozy.round(g, rx - 2, cy + 88, rw + 2, 24, Cozy.GOLD_HI);
            Cozy.text(g, font, clip("Today's craving bonus", rw - 6), rx + 3, cy + 91, Cozy.GOLD_LO);
            Cozy.text(g, font, clip(hot, rw - 6), rx + 3, cy + 101, Cozy.TEXT);
        }

        // tip or latest news
        String tip = setupTip();
        int ty = cy + 124;
        Cozy.well(g, cx + 6, ty - 4, W - 32, 26, Cozy.CREAM_HI);
        if (tip != null) {
            Cozy.text(g, font, "Tip", cx + 12, ty, Cozy.GOLD_LO);
            Cozy.text(g, font, clip(tip, W - 46), cx + 12, ty + 10, Cozy.TEXT_SOFT);
        } else {
            ListTag ev = data.getList("Events", Tag.TAG_STRING);
            ListTag rv = data.getList("Reviews", Tag.TAG_STRING);
            Cozy.text(g, font, ev.isEmpty() ? "Waiting for the first customer..." : clip(ev.getString(0), W - 46), cx + 12, ty, Cozy.TEXT_SOFT);
            Cozy.text(g, font, rv.isEmpty() ? "No reviews yet" : clip("\u201c" + rv.getString(0) + "\u201d", W - 46), cx + 12, ty + 10, Cozy.GOLD_LO);
        }
    }

    private String setupTip() {
        if (data.getInt("Boards")==0 && data.getInt("Seats")>0) return "Choose dishes on a Menu Board.";
        if (data.getInt("Shelves")==0 && data.getInt("Boards")==0) return "Place a shelf or Menu Board nearby.";
        if (data.getInt("Boards") > 0 && data.getInt("Seats") == 0) return "Put chairs next to a dining table.";
        if (data.getInt("Seats") > 0 && data.getInt("Counters") == 0) return "A counter lets waiters pick up meals.";
        return null;
    }

    private void row(GuiGraphics g, int x, int w, int y, ItemStack icon, String label, int n) {
        g.pose().pushPose();
        g.pose().translate(x, y - 2, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.renderItem(icon, 0, 0);
        g.pose().popPose();
        String v = String.valueOf(n);
        Cozy.text(g, font, clip(label, w - 22 - font.width(v)), x + 16, y + 1, Cozy.TEXT_SOFT);
        Cozy.text(g, font, v, x + w - font.width(v), y + 1, Cozy.TEXT);
    }

    private void hoursButtons(int cx,int cy) {
        String[] keys={"day","night","always","custom"};
        String[] labels={"Day","Night","24 hr","Custom"};
        var icons = new net.minecraft.world.item.Item[]{Items.SUNFLOWER,Items.LANTERN,Items.CLOCK,Items.WRITABLE_BOOK};
        for(int i=0;i<4;i++) {
            String key=keys[i];
            var button=new CozyButton(cx+5+i*68,cy+4,65,18,Component.literal(labels[i]),
                data.getInt("Hours")==i ? CozyButton.Style.GREEN : CozyButton.Style.WOOD,
                ()->send(RegisterBlockEntity.A_HOURS,key));
            addRenderableWidget(button.icon(new ItemStack(icons[i])));
        }
        if(data.getInt("Hours")==3) {
            for(int i=0;i<2;i++) {
                String key=i==0 ? "start" : "end";
                int left=cx+9+136*i;
                addRenderableWidget(new CozyButton(left,cy+54,18,16,Component.literal("-"),CozyButton.Style.STEEL,
                    ()->send(RegisterBlockEntity.A_HOURS,key+"-")));
                addRenderableWidget(new CozyButton(left+107,cy+54,18,16,Component.literal("+"),CozyButton.Style.STEEL,
                    ()->send(RegisterBlockEntity.A_HOURS,key+"+")));
            }
        }
    }

    private void hours(GuiGraphics g) {
        int x=x0+10,y=y0+58, mode=data.getInt("Hours");
        int from=mode==3 ? data.getInt("FromHour") : mode==1 ? 19 : 6;
        int to=mode==3 ? data.getInt("ToHour") : mode==1 ? 6 : 19;
        for(int i=0;i<2;i++) {
            int left=x+5+136*i;
            Cozy.well(g,left,y+28,133,47,Cozy.CREAM_LO);
            Cozy.center(g,font,i==0?"Doors open":"Last admission",left+66,y+36,Cozy.TEXT_SOFT);
            String clock=dev.namisan.bento.block.ShiftRoster.clock(i==0?from:to);
            Cozy.center(g,font,mode==2 ? (i==0?"All day":"All night") : clock,left+66,y+58,Cozy.TEAL);
        }
        for(int i=0;i<24;i++) {
            boolean in=dev.namisan.bento.block.ShiftRoster.scheduled(mode,from,to,i*1000L);
            int c = !in ? Cozy.CREAM_LO : i<13 ? Cozy.GOLD : Cozy.TEAL;
            Cozy.round(g,x+8+i*11,y+81,10,7,c);
        }
        Cozy.text(g,font,"6 am",x+8,y+91,Cozy.TEXT_SOFT);
        Cozy.center(g,font,"Noon",x+79,y+91,Cozy.TEXT_SOFT);
        Cozy.center(g,font,"6 pm",x+145,y+91,Cozy.TEXT_SOFT);
        Cozy.center(g,font,"Midnight",x+211,y+91,Cozy.TEXT_SOFT);
        Cozy.round(g,x+6,y+106,268,34,Cozy.CREAM_HI);
        // Center the complete row, including the indicator, divider and emerald.
        String status=clip(data.getString("ShiftStatus"),108);
        String wage=clip(RegisterBlockEntity.WAGE+" per worker per day",112);
        int mid=x+140;
        int start=mid-(font.width(status)+font.width(wage)+40)/2;
        int divider=start+font.width(status)+20;
        Cozy.round(g,start,y+113,6,6,data.getBoolean("Trading") ? Cozy.GREEN : Cozy.GOLD);
        Cozy.text(g,font,status,start+10,y+112,Cozy.TEAL);
        g.fill(divider,y+111,divider+1,y+121,Cozy.CREAM_LO);
        Cozy.gem(g,divider+10,y+113);
        Cozy.text(g,font,wage,divider+20,y+112,Cozy.TEXT);
        String note=!data.getBoolean("Open") ? "Tap Closed to resume these hours."
            : mode==2 ? "Staff stay on duty through the night." : "Staff finish serving before heading home.";
        Cozy.center(g,font,clip(note,252),mid,y+126,Cozy.TEXT_SOFT);
    }

    private void staff(GuiGraphics g) {
        int cx = x0 + 10, cy = y0 + 58;
        hireCard(g, cx + 4, cy + 4, "Cashier", "Rings up the line", new ItemStack(BentoRegistry.REGISTER.get()));
        hireCard(g, cx + 140, cy + 4, "Waiter", "Staff limit: " + Math.max(1, data.getInt("MaxWaiters")), new ItemStack(Items.BOWL));
        Cozy.text(g, font, "Your team", cx + 8, cy + 61, Cozy.TEXT);
        String wage = RegisterBlockEntity.WAGE + " emeralds each per day";
        Cozy.text(g, font, wage, x0 + W - 18 - font.width(wage), cy + 61, Cozy.TEXT_SOFT);
        ListTag staff = data.getList("Staff", Tag.TAG_COMPOUND);
        if (staff.isEmpty()) Cozy.text(g, font, clip("Nobody yet. You can run the till yourself!", W - 36), cx + 8, cy + 82, Cozy.TEXT_SOFT);
        for (int i = 0; i < Math.min(4, staff.size()); i++) {
            CompoundTag s = staff.getCompound(i);
            int y = cy + 75 + i * 17;
            Cozy.round(g, cx + 4, y, W - 28, 15, i % 2 == 0 ? Cozy.CREAM_LO : Cozy.CREAM_HI);
            int role = s.getInt("Role");
            int badge = role == 0 ? Cozy.WOOD : role == 1 ? Cozy.TEAL : Cozy.GREY;
            Cozy.round(g, cx + 8, y + 2, 46, 11, badge);
            Cozy.center(g, font, role == 0 ? "Cashier" : role == 1 ? "Waiter" : "Away", cx + 31, y + 4, Cozy.TEXT_LIGHT);
            Cozy.text(g, font, clip(s.getString("Name"), 76), cx + 60, y + 4, Cozy.TEXT);
            Cozy.text(g, font, s.getBoolean("Home") ? "off duty" : s.getBoolean("Leaving") ? "leaving" : s.getBoolean("Break") ? "on break" : "working", cx + 150, y + 4, s.getBoolean("Home") || s.getBoolean("Leaving") ? Cozy.TEXT_SOFT : s.getBoolean("Break") ? Cozy.RED_LO : Cozy.GREEN_LO);
        }
    }

    private void team(GuiGraphics g) {
        int cx = x0 + 10, cy = y0 + 58;
        Cozy.text(g, font, "Team", cx + 8, cy + 30, Cozy.TEXT);
        ListTag mem = data.getList("Members", Tag.TAG_COMPOUND);
        // Only owners with teammates need a column for Remove.
        boolean actions=data.getBoolean("IsOwner") && mem.stream().anyMatch(t->!((CompoundTag)t).getBoolean("Owner"));
        int rung=cx+(actions?145:178), collected=cx+(actions?199:243);
        Cozy.center(g,font,"Rang up",rung,cy+30,Cozy.TEAL);
        Cozy.center(g,font,"Collected",collected,cy+30,Cozy.TEXT_SOFT);
        for (int i = 0; i < Math.min(5, mem.size()-teamPage*5); i++) {
            CompoundTag m = mem.getCompound(teamPage*5+i);
            int y = cy + 44 + i * 16;
            Cozy.round(g, cx + 4, y, W - 28, 14, i % 2 == 0 ? Cozy.CREAM_LO : Cozy.CREAM_HI);
            Cozy.round(g, cx + 8, y + 4, 6, 6, m.getBoolean("Online") ? Cozy.GREEN : Cozy.GREY);
            String name=m.getString("Name");
            String role=m.getBoolean("Owner")?" (owner)":"";
            int available=rung-28-(cx+18);
            float scale=Math.min(1f,available/(float)Math.max(1,font.width(name+role)));
            g.pose().pushPose();
            g.pose().translate(cx+18,y+7,0);
            g.pose().scale(scale,scale,1);
            Cozy.text(g,font,name,0,-4,Cozy.TEXT);
            if(!role.isEmpty()) Cozy.text(g,font,role,font.width(name),-4,Cozy.TEAL);
            g.pose().popPose();
            number(g,m.getInt("Rung"),rung,y+3,48,Cozy.TEAL);
            number(g,m.getInt("Collected"),collected,y+3,48,Cozy.TEXT_SOFT);
        }
        String note = data.getBoolean("Locked") ? "Only the team can run this shop." : "Anyone who helps joins the team.";
        if(mem.size()>5) Cozy.center(g,font,(teamPage+1)+" of "+((mem.size()+4)/5),cx+235,cy+132,Cozy.TEXT);
        Cozy.text(g,font,clip(note,mem.size()>5?186:W-36),cx+8,cy+132,Cozy.TEXT_SOFT);
    }

    private void hireCard(GuiGraphics g, int x, int y, String title, String sub, ItemStack icon) {
        Cozy.well(g, x, y, 132, 52, Cozy.CREAM_HI);
        g.renderItem(icon, x + 6, y + 7);
        Cozy.text(g, font, title, x + 26, y + 6, Cozy.TEXT);
        Cozy.text(g, font, clip(sub, 102), x + 26, y + 17, Cozy.TEXT_SOFT);
    }

    private void amount(GuiGraphics g,String label,int x,int y,int width,int color) {
        float scale=Math.min(1f,(width-10f)/Math.max(1,font.width(label)));
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        Cozy.text(g,font,label,0,0,color);
        g.pose().popPose();
        Cozy.gem(g,x+Math.round(font.width(label)*scale)+2,y+1);
    }

    private void number(GuiGraphics g,int n,int cx,int y,int limit,int color) {
        String text=Integer.toString(n);
        if(limit<30 && n>=1000) {
            int unit=n>=1000000000 ? 1000000000 : n>=1000000 ? 1000000 : 1000;
            text=n/unit+(unit==1000 ? "k" : unit==1000000 ? "M" : "B");
        }
        float fit=Math.min(1f,limit/(float)Math.max(1,font.width(text)));
        g.pose().pushPose();
        g.pose().translate(cx,y+4,0);
        g.pose().scale(fit,fit,1);
        Cozy.center(g,font,text,0,-4,color);
        g.pose().popPose();
    }

    private void ledger(GuiGraphics g, int mx, int my) {
        int cx = x0 + 10, cy = y0 + 58;
        Cozy.text(g, font, "Last 7 days", cx + 8, cy + 6, Cozy.TEXT);
        int[] hist = data.getIntArray("History");
        int[] days = new int[7];
        days[6] = data.getInt("Today");
        for (int i = 0; i < 6; i++) days[5 - i] = i < hist.length ? hist[i] : 0;
        int max = 1;
        for (int d : days) max = Math.max(max, d);
        int bx = cx + 8, by = cy + 18, bh = 70;
        Cozy.well(g, bx, by, 150, bh + 14, Cozy.CREAM_LO);
        for (int i = 0; i < 7; i++) {
            int h = (int) Math.round((bh - 12) * days[i] / (double) max);
            int x = bx + 8 + i * 20;
            int top = by + bh - h;
            if (h > 0) {
                Cozy.round(g, x, top, 14, h, i == 6 ? Cozy.GOLD_LO : Cozy.TEAL_LO);
                Cozy.round(g, x, top, 14, Math.max(1, h - 2), i == 6 ? Cozy.GOLD : Cozy.TEAL_HI);
            }

            if (days[i] > 0) number(g,days[i],x+7,top-9,18,Cozy.TEXT_SOFT);
            Cozy.center(g, font, i == 6 ? "now" : "-" + (6 - i), x + 7, by + bh + 3, Cozy.TEXT_SOFT);
        }
        // level progress
        long life = data.getLong("Lifetime"), at = data.getLong("LevelAt"), next = data.getLong("NextAt");
        Cozy.text(g, font, "Level: " + data.getString("LevelName"), cx + 8, cy + 112, Cozy.TEXT);
        Cozy.well(g, cx + 8, cy + 122, 150, 10, Cozy.WOOD_DEEP);
        float prog = next < 0 ? 1f : (float) Math.min(1.0, (life - at) / (double) Math.max(1, next - at));
        if (prog > 0) Cozy.round(g, cx + 10, cy + 124, Math.max(2, (int) (146 * prog)), 6, Cozy.GOLD);
        String nx = next < 0 ? "Highest level reached!" : String.format("%,d more to %s", Math.max(0,next-life), data.getString("NextName"));
        Cozy.text(g, font, clip(nx, 150), cx + 8, cy + 136, Cozy.TEXT_SOFT);

        int rx = cx + 172;
        Cozy.text(g, font, "All time", rx, cy + 6, Cozy.TEXT);
        amount(g,String.valueOf(data.getLong("Lifetime")),rx,cy+18,101,Cozy.TEXT);
        Cozy.text(g, font, clip(data.getInt("Served")+" served",101), rx, cy + 30, Cozy.TEXT_SOFT);
        Cozy.text(g, font, "Best today", rx, cy + 48, Cozy.TEXT);
        CompoundTag top = data.getCompound("Top");
        List<String> keys = new ArrayList<>(top.getAllKeys());
        keys.sort((a, b) -> top.getInt(b) - top.getInt(a));
        if (keys.isEmpty()) Cozy.text(g, font, "no sales yet", rx, cy + 60, Cozy.TEXT_SOFT);
        for (int i = 0; i < Math.min(4, keys.size()); i++) {
            ResourceLocation id = ResourceLocation.tryParse(keys.get(i));
            ItemStack s = id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
            int y = cy + 58 + i * 17;
            g.renderItem(s, rx, y);
            Cozy.text(g, font, "x" + top.getInt(keys.get(i)), rx + 19, y + 5, Cozy.TEXT_SOFT);
            if (mx >= rx && mx < rx + 16 && my >= y && my < y + 16) g.renderTooltip(font, s, mx, my);
        }
    }

    private String clip(String s, int w) {
        if (font.width(s) <= w) return s;
        return font.plainSubstrByWidth(s, w - font.width("...")) + "...";
    }

    void tickReport() { send(RegisterBlockEntity.A_REFRESH,""); }
    private int refreshTicks;
    @Override public void tick() {
        if (++refreshTicks>=20) {
            refreshTicks=0;
            send(RegisterBlockEntity.A_REFRESH,"");
        }
    }
    @Override public boolean isPauseScreen() { return false; }
}
