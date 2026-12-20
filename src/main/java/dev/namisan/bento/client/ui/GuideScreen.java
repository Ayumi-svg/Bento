package dev.namisan.bento.client.ui;

import dev.namisan.bento.BentoRegistry;
import dev.namisan.bento.shop.Milestone;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;

public final class GuideScreen extends Screen {
    private record Tip(Item icon,String title,String text) {}
    private record Chapter(String name,Tip... tips) {}
    private static final Chapter[] BOOK={
        new Chapter("Start here",
            new Tip(Items.CHEST,"Set up shop","Place your register. Use its name tag to rename the shop."),
            new Tip(Items.EMERALD,"Pick a trade","Stock shelves for shopping or set a menu for seated diners."),
            new Tip(Items.OAK_SIGN,"Open the doors","Check Hours and switch on the register. Leave a clear path in.")),
        new Chapter("Market",
            new Tip(Items.BARREL,"Stock up","Use a display shelf, pastry case or crate. Each holds six offers."),
            new Tip(Items.GOLD_NUGGET,"Set a price","Choose a bundle size and price. Tap its tag for a fair price."),
            new Tip(Items.EMERALD,"At the till","Serve the queue at the register. Give correct change for better reviews.")),
        new Chapter("Shop links",
            new Tip(Items.COMPASS,"One shelf, one till","Nearest till wins, even through walls. Range is 12 across and 4 up or down."),
            new Tip(Items.LEAD,"Assign a shelf","As owner, sneak-use this book on a register, then on a shelf within 60 seconds."),
            new Tip(Items.SHEARS,"Check or reset","Sneak-use a shelf to check. Link the same pair again for auto mode.")),
        new Chapter("Dining",
            new Tip(Items.OAK_STAIRS,"Set the tables","Put a chair beside a table. Hang a menu board near the register."),
            new Tip(Items.WRITABLE_BOOK,"Plan the menu","Browse or add held food. One board lists 9 dishes. Pair two for 18."),
            new Tip(Items.MUSHROOM_STEW,"Serve the order","Hand over the requested dish or stock the serving counter for a waiter.")),
        new Chapter("Staff",
            new Tip(Items.GOLD_INGOT,"Hire help","Keep 8 emeralds in the till per hire and 2 per worker for daily wages."),
            new Tip(Items.CLOCK,"Plan shifts","Use Hours for day, night or custom shifts. Staff finish serving before leaving."),
            new Tip(Items.PLAYER_HEAD,"Invite a friend","Use Team to invite nearby players. Restrict access for a private shop.")),
        new Chapter("Growth",
            new Tip(Items.NETHER_STAR,"Win good reviews","Match cravings, serve quickly and keep stock ready. Click the star badge for details."),
            new Tip(Items.PAPER,"Review the day","Check Ledger for daily reports. Compare earnings, wages and best sellers."),
            new Tip(Items.BELL,"Collect milestones","Ledger > Goals tracks each shop. Find your awards in Advancements."))
    };
    private final ShopScreen parent;
    private CompoundTag snapshot;
    private int x,y,page;
    private long opened;
    public GuideScreen() { this(null,null); }
    public GuideScreen(ShopScreen parent,CompoundTag snapshot) {
        super(Component.literal(snapshot==null?"Bento Guidebook":"Shop milestones"));
        this.parent=parent;
        this.snapshot=snapshot;
    }
    public boolean update(net.minecraft.core.BlockPos pos, CompoundTag fresh) {
        if(parent==null || !parent.pos().equals(pos)) return false;
        parent.update(fresh);
        snapshot=fresh;
        return true;
    }
    @Override public void tick(){ if(parent!=null) parent.tick(); }
    @Override public void onClose(){ minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen(){ return false; }
    private CozyButton button(int dx,int dy,int w,String name,CozyButton.Style style,Runnable run){
        return addRenderableWidget(new CozyButton(x+dx,y+dy,w,19,Component.literal(name),style,run));
    }
    private void select(int i){ page=i; rebuildWidgets(); }
    @Override protected void init(){
        x=(width-300)/2; y=(height-220)/2; opened=Util.getMillis();
        if(snapshot==null){
            for(int i=0;i<BOOK.length;i++){
                int j=i;
                button(10,35+i*24,83,BOOK[i].name,i==page?CozyButton.Style.GOLD:CozyButton.Style.TAB,
                    ()->select(j)).icon(new ItemStack(BOOK[i].tips[0].icon));
            }
            button(101,191,55,"Prev",CozyButton.Style.CREAM,()->select(page-1)).active=page>0;
            button(161,191,55,"Next",CozyButton.Style.CREAM,()->select(page+1)).active=page<BOOK.length-1;
        }
        button(221,191,69,parent==null?"Done":"Back",CozyButton.Style.GREEN,this::onClose);
    }
    private void icon(GuiGraphics g,Item item,int left,int top){
        Cozy.round(g,left,top,22,22,Cozy.CREAM_LO);
        g.renderItem(new ItemStack(item),left+3,top+3);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt){
        renderTransparentBackground(g);
        g.pose().pushPose();
        Cozy.popIn(g,opened,x+150,y+110);
        Cozy.wood(g,x,y,300,220);
        g.renderItem(new ItemStack(snapshot==null?BentoRegistry.GUIDE_ICON.get():Items.GOLD_INGOT),x+12,y+9);
        Cozy.title(g,font,getTitle().getString(),x+34,y+13);
        Cozy.round(g,x+211,y+8,79,18,Cozy.TEAL);
        if(snapshot==null){
            Cozy.center(g,font,(page+1)+" of "+BOOK.length,x+250,y+13,Cozy.CREAM_HI);
            for(int i=0;i<3;i++){
                Tip t=BOOK[page].tips[i];
                int left=x+100,top=y+32+i*52;
                Cozy.card(g,left,top,190,49);
                icon(g,t.icon,left+6,top+13);
                Cozy.text(g,font,t.title,left+34,top+6,Cozy.TEAL);
                var lines=font.split(Component.literal(t.text),151);
                float scale=lines.size()>3?0.86f:1f;
                g.pose().pushPose();
                g.pose().translate(left+34,top+18,0);
                g.pose().scale(scale,scale,1);
                int line=0;
                for(var s:font.split(Component.literal(t.text),(int)(151/scale)))
                    g.drawString(font,s,0,line++*9,Cozy.TEXT,false);
                g.pose().popPose();
            }
        } else {
            int done=0,i=0;
            for(var m:Milestone.values()){
                int left=x+10+(i%2)*142,top=y+32+(i/2)*52;
                i++;
                long n=m.progress(snapshot);
                boolean earned=n==m.goal;
                if(earned)done++;
                Cozy.card(g,left,top,138,49);
                icon(g,m.icon,left+5,top+6);
                Cozy.text(g,font,m.title,left+31,top+7,Cozy.TEAL);
                Cozy.text(g,font,m.goal+" "+m.unit,left+31,top+19,Cozy.TEXT);
                Cozy.round(g,left+6,top+34,82,6,Cozy.CREAM_LO);
                if(n>0)Cozy.round(g,left+6,top+34,Math.max(4,(int)(82*n/m.goal)),6,earned?Cozy.GREEN:Cozy.GOLD);
                Cozy.center(g,font,earned?"Done":String.valueOf(n),left+112,top+33,earned?Cozy.EMERALD_LO:Cozy.TEXT);
            }
            Cozy.center(g,font,done+" of "+i,x+250,y+13,Cozy.CREAM_HI);
            Cozy.text(g,font,"Awards in Advancements",x+13,y+197,Cozy.CREAM_HI);
        }
        for(var w:renderables)w.render(g,mx,my,pt);
        g.pose().popPose();
    }
}
