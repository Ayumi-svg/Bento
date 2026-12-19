package dev.namisan.bento.client.ui;

import dev.namisan.bento.ClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import java.util.*;

public final class ReportScreen extends Screen {
    // Sleep and register packets can arrive in either order. Wait for the bed screen to close.
    private static final Map<UUID,CompoundTag> pending=new LinkedHashMap<>();
    private static final Map<Integer,ListTag> notices=new LinkedHashMap<>();
    private static int serial;
    private static ListTag requested;
    private static Object world;
    private static long deadline,ready;
    private static void sync(Minecraft mc) {
        if(world!=mc.level) { world=mc.level; ReportCard.clear(); pending.clear(); notices.clear(); requested=null; deadline=ready=0; }
    }
    public static void receive(Minecraft mc,CompoundTag day) {
        sync(mc);
        long now=Util.getMillis();
        if(mc.player==null || !ClientConfig.MORNING.get()) return;
        if(mc.player.isSleeping()) deadline=now+15000;
        if(pending.isEmpty()) ready=now+950;
        pending.put(day.getUUID("Shop"),day);
    }
    public static void checkMorning(Minecraft mc) {
        sync(mc);
        ReportCard.tick(mc);
        if(mc.player==null || mc.level==null) return;
        long now=Util.getMillis();
        if(!mc.player.isAlive() || !ClientConfig.MORNING.get()) {
            ReportCard.clear(); pending.clear(); requested=null; deadline=0; return;
        }
        if(mc.player.isSleeping()) { deadline=now+15000; return; }
        if(requested!=null && mc.screen==null) {
            mc.setScreen(new ReportScreen(null,requested));
            requested=null;
        }
        if(pending.isEmpty() || now<ready) return;
        boolean wake=now<=deadline;
        if(wake && (mc.screen!=null || mc.options.hideGui)) return;
        ListTag pages=new ListTag();
        pending.values().stream().sorted(Comparator.comparingInt((CompoundTag t)->t.getInt("Gross")).reversed())
            .forEach(pages::add);
        pending.clear(); deadline=0;
        if(wake) {
            ReportCard.clear();
            mc.setScreen(new ReportScreen(null,pages));
            return;
        }
        notices.put(++serial,pages);
        ReportCard.show(serial,pages);
        if(notices.size()>5) notices.remove(notices.keySet().iterator().next());
        String label=pages.size()==1 ? "Daily report" : "Daily reports ("+pages.size()+" shops)";
        var click=new net.minecraft.network.chat.ClickEvent(
            net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/bentoreport "+serial);
        mc.gui.getChat().addMessage(Component.literal(label+" • Open")
            .withStyle(style->style.withColor(Cozy.GOLD_HI & 0xffffff).withUnderlined(true).withClickEvent(click)));
    }

    // Local test data only. Never insert a sample into the player's five real notices.
    private static ListTag sample() {
        var day=new CompoundTag();
        day.putString("Name","Preview Café");
        day.putLong("Day",1);
        day.putInt("Stars",4);
        day.putInt("Gross",78);
        day.putLong("Net",74);
        day.putInt("Wages",4);
        day.putInt("Guests",12);
        day.putInt("Meals",8);
        var list=new ListTag();
        list.add(day);
        return list;
    }

    public static int preview() {
        var mc=Minecraft.getInstance();
        sync(mc);
        if(mc.player==null) return 0;
        String error=null;
        if(mc.getSingleplayerServer()==null || !mc.player.hasPermissions(2))
            error="Preview needs a singleplayer world with cheats enabled.";
        else if(!ClientConfig.MORNING.get() || !ClientConfig.HUD.get() || !ClientConfig.SHOW_CARDS.get() || mc.options.hideGui)
            error="Show the HUD, Shift Cards and Reports to preview.";
        else if(ReportCard.realNotice() || !pending.isEmpty() || requested!=null)
            error="A real report is ready. Try the preview after it closes.";
        if(error!=null) {
            mc.gui.getChat().addMessage(Component.literal(error));
            return 0;
        }
        ReportCard.show(0,sample());
        return 1;
    }

    static void openSample() {
        requested=sample();
        ReportCard.dismiss(0);
    }

    public static int openNotice(int id) {
        var mc=Minecraft.getInstance();
        sync(mc);
        requested=notices.get(id);
        if(requested==null || !ClientConfig.MORNING.get()) {
            requested=null;
            mc.gui.getChat().addMessage(Component.literal("View recent reports in the Ledger."));
            return 0;
        }
        ReportCard.dismiss(id);
        return 1;
    }

    private final ShopScreen parent;
    private ListTag pages;
    private int refresh;
    public void update(net.minecraft.core.BlockPos pos,CompoundTag data) {
        if(parent==null || !parent.pos().equals(pos)) return;
        var next=data.getList("Reports",Tag.TAG_COMPOUND);
        if(next.isEmpty() || !next.getCompound(0).getUUID("Shop").equals(pages.getCompound(0).getUUID("Shop"))) return;
        parent.update(data);
        if(index==0) {
            boolean changed=pages.size()!=next.size();
            pages=next;
            if(changed) rebuildWidgets();
        }
    }
    @Override public void tick() {
        if(parent!=null && index==0 && ++refresh>=20) {
            refresh=0;
            parent.tickReport();
        }
    }
    private int x,y,index;
    private long start;
    private int played;
    private boolean service;
    private long sweep;
    ReportScreen servicePage() { service=true; return this; }
    private static final ResourceLocation GOLD = dev.namisan.bento.Bento.id("textures/gui/star_gold.png");
    private static final ResourceLocation EMPTY = dev.namisan.bento.Bento.id("textures/gui/star_empty.png");
    private static final int[] STAR_X={85,115,150,185,215}, STAR_Y={28,14,5,14,28}, SIZE={28,34,38,34,28};
    private static final int[] TILT={-22,-12,0,12,22};
    private int starAt(int mx,int my) {
        for(int i=0;i<5;i++)
            if(Math.hypot(mx-x-STAR_X[i],my-y-STAR_Y[i])<SIZE[i]*.47) return i;
        return -1;
    }
    private void rating(GuiGraphics g,CompoundTag t) {
        if(!t.contains("Stars")) {
            Cozy.center(g,font,"Rating not recorded",x+150,y+19,Cozy.CREAM_LO);
            return;
        }
        int count=Math.clamp(t.getInt("Stars"),0,5);
        long elapsed=Util.getMillis()-start;
        int earned=Math.clamp((elapsed-230)/165+1,0,count);
        if(elapsed<230) earned=0;
        if(earned>played) { UiPops.star(earned-1); played=earned; }
        // Paint the bouncing star last so its tips pass in front of its neighbours.
        for(int i=0;i<5;i++) if(i!=earned-1) drawStar(g,i,i<earned,elapsed);
        if(earned>0) drawStar(g,earned-1,true,elapsed);
    }
    private void drawStar(GuiGraphics g,int i,boolean lit,long elapsed) {
        float age=Math.clamp((elapsed-230-165*i)/460f,0f,1f);
        float wave=lit?(float)(Math.sin(age*3*Math.PI)*(1-age)*(1-age)):0;
        float scale=SIZE[i]*(lit?1+.48f*wave:.86f)/128;
        g.pose().pushPose();
        g.pose().translate(x+STAR_X[i],y+STAR_Y[i]-6*wave,10);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(TILT[i]+(i%2==0?-15:15)*wave));
        g.pose().scale(scale,scale,1);
        g.blit(lit?GOLD:EMPTY,-64,-64,0,0,128,128,128,128);
        g.pose().popPose();
    }
    public ReportScreen(ShopScreen parent,ListTag pages) {
        super(Component.literal("Daily reports"));
        this.parent=parent;
        this.pages=pages;
    }
    private void page(int delta) {
        start=0; index+=delta;
        rebuildWidgets();
    }
    private CozyButton button(int left,int w,String label,CozyButton.Style style,Runnable action) {
        return addRenderableWidget(new CozyButton(x+left,y+194,w,18,Component.literal(label),style,action));
    }
    @Override protected void init() {
        x=(width-300)/2; y=(height-238)/2+18;
        if(pages.getCompound(index).contains("Service")) {
            if(service) sweep=Util.getMillis();
            addRenderableWidget(new CozyButton(x+232,y+13,58,18,
                Component.literal(service?"Sales":"Service"),CozyButton.Style.GOLD,()->{
                    service=!service;
                    rebuildWidgets();
                }));
        }
        if(start==0) { start=Util.getMillis(); played=0; }
        button(10,23,"<",CozyButton.Style.WOOD,()->page(-1)).active=index>0;
        button(94,23,">",CozyButton.Style.WOOD,()->page(1)).active=index+1<pages.size();
        boolean auto=ClientConfig.MORNING.get();
        button(124,105,auto?"Reports: On":"Reports: Off",auto?CozyButton.Style.STEEL:CozyButton.Style.CREAM,()->{
            ClientConfig.MORNING.set(!ClientConfig.MORNING.get());
            ClientConfig.SPEC.save();
            rebuildWidgets();
        }).icon(new ItemStack(Items.YELLOW_BED));
        button(235,55,parent==null?"Done":"Back",CozyButton.Style.GREEN,this::onClose);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){minecraft.setScreen(parent);}
    private String fit(String s,int w) {
        return font.width(s)<=w?s:font.plainSubstrByWidth(s,w-font.width("..."))+"...";
    }
    private void metric(GuiGraphics g,int left,Item icon,String label,String value,int color,int delay) {
        float t=Math.clamp((Util.getMillis()-start-delay)/320f,0f,1f);
        int top=y+37+Math.round((1-Cozy.easeOutBack(t))*4);
        Cozy.card(g,left,top,90,40);
        g.renderItem(new ItemStack(icon),left+5,top+5);
        Cozy.text(g,font,label,left+25,top+9,Cozy.TEXT_SOFT);
        Cozy.center(g,font,fit(value,82),left+45,top+25,color);
    }
    private void line(GuiGraphics g,int dy,String key,String value) {
        Cozy.text(g,font,key,x+18,y+dy,Cozy.TEXT_SOFT);
        Cozy.text(g,font,value,x+139-font.width(value),y+dy,Cozy.TEXT);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt) {
        renderTransparentBackground(g);
        var t=pages.getCompound(index);
        boolean live=t.getBoolean("Live"),partial=t.getBoolean("Partial");
        int guests=t.getInt("Guests"),gross=t.getInt("Gross");
        long net=t.getLong("Net");
        g.pose().pushPose();
        Cozy.popIn(g,start,x+150,y+101);
        Cozy.wood(g,x,y-18,300,238);

        g.renderItem(new ItemStack(Items.WRITABLE_BOOK),x+11,y-18+10);
        Cozy.title(g,font,fit(t.getString("Name"),75),x+32,y-18+8);
        Cozy.text(g,font,live?"Today":"Report",x+32,y-18+21,Cozy.CREAM);
        Cozy.round(g,x+224,y-18+9,66,19,Cozy.WOOD_DEEP);
        Cozy.center(g,font,fit("Day "+t.getLong("Day"),58),x+257,y-18+15,Cozy.GOLD_HI);
        boolean showing=service && t.contains("Service");
        ItemStack hovered=ItemStack.EMPTY;
        if(showing) {
            ServiceView.draw(g,font,x,y,t,Math.clamp((Util.getMillis()-sweep)/600f,0f,1f),mx,my);
        } else {
            metric(g,x+10,Items.EMERALD,"Earnings",""+gross,Cozy.TEAL,0);
            metric(g,x+105,Items.BREAD,"Served",""+guests,Cozy.TEXT,55);
            metric(g,x+200,Items.EMERALD_BLOCK,live?"Est. net":"Net",partial?"—":(net>0?"+":"")+net,net<0?Cozy.RED_LO:Cozy.GREEN_LO,110);

            Cozy.card(g,x+10,y+82,137,81);
            Cozy.card(g,x+152,y+82,138,81);
            Cozy.text(g,font,"Breakdown",x+18,y+89,Cozy.TEAL);
            Cozy.text(g,font,"Best sellers",x+160,y+89,Cozy.TEAL);
            g.fill(x+18,y+100,x+139,y+101,Cozy.CREAM_LO);
            g.fill(x+160,y+100,x+282,y+101,Cozy.CREAM_LO);
            line(g,106,"Meals",partial?"—":""+t.getInt("Meals"));
            line(g,120,"Tips included",partial?"—":""+t.getInt("Tips"));
            line(g,134,live?"Est. wages":"Wages",""+t.getInt("Wages"));
            line(g,148,"Auto bills",partial?"—":""+t.getInt("Bills"));
            var best=t.getList("Best",Tag.TAG_COMPOUND);
            if(best.isEmpty()) Cozy.center(g,font,"No sales yet",x+221,y+127,Cozy.TEXT_SOFT);
            for(int i=0;i<Math.min(3,best.size());i++) {
                var item=best.getCompound(i);
                var id=ResourceLocation.tryParse(item.getString("Item"));
                var stack=id==null?ItemStack.EMPTY:new ItemStack(BuiltInRegistries.ITEM.get(id));
                int top=y+104+18*i;
                String count="x"+item.getInt("Count");
                int right=x+282-font.width(count);
                g.renderItem(stack,x+158,top);
                Cozy.text(g,font,fit(stack.isEmpty()?"Unknown":stack.getHoverName().getString(),right-x-181),x+177,top+4,Cozy.TEXT);
                Cozy.text(g,font,count,right,top+4,Cozy.TEAL);
                if(mx>=x+156 && mx<x+285 && my>=top && my<top+17) hovered=stack;
            }
            long change=(long)gross-t.getInt("Previous");
            String info=t.getBoolean("Interrupted") ? (partial?"Interrupted day • Partial tracking":"Interrupted day • Recorded totals only")
                :partial?"Partial day • Full tracking begins tomorrow"
                :live?"Estimate after wages and automatic bills"
                :!t.contains("Previous")?"Net is earnings less wages and auto bills"
                :change==0?"Earnings matched the previous day":Math.abs(change)+(change>0?" more":" fewer")+" emeralds than the day before";
            Cozy.round(g,x+10,y+168,280,20,Cozy.CREAM_LO);
            Cozy.center(g,font,fit(info,268),x+150,y+174,Cozy.TEAL);
        }
        rating(g,t);
        Cozy.center(g,font,(index+1)+" of "+pages.size(),x+63,y+199,Cozy.TEXT_LIGHT);
        for(var widget:renderables) widget.render(g,mx,my,pt);
        g.pose().popPose();
        if(starAt(mx,my)>=0 && t.contains("Stars"))
            g.renderTooltip(font,Component.literal((live?"Shop rating: ":"Closing rating: ")+t.getInt("Stars")+" of 5"),mx,my);
        else if(mx>=x+32 && mx<x+107 && my>=y-10 && my<y && font.width(t.getString("Name"))>75)
            g.renderTooltip(font,Component.literal(t.getString("Name")),mx,my);
        else if(!hovered.isEmpty()) g.renderTooltip(font,hovered,mx,my);
        else if(!showing && mx>=x+200 && mx<x+290 && my>=y+37 && my<y+77)
            g.renderTooltip(font,Component.literal("Earnings less wages and automatic bills"),mx,my);
    }
}
