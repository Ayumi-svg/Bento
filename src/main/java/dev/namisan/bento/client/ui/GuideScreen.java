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
            new Tip(BentoRegistry.REGISTER.get().asItem(),"Set up shop","Place a register. Click its name tag icon to name your shop on the HUD."),
            new Tip(BentoRegistry.CASE.get().asItem(),"Pick a trade","Stock shelves for quick sales. For a café, add a menu and seats within 12 blocks."),
            new Tip(BentoRegistry.SIGN.get().asItem(),"Open the doors","Choose a shift in Hours. Set Auto to follow it. Leave a path to the till.")),
        new Chapter("Market",
            new Tip(BentoRegistry.SHELF.get().asItem(),"Stock up","Use a display shelf, pastry case or crate. Each holds six offers."),
            new Tip(Items.GOLD_NUGGET,"Set a price","Amount sets units per sale. Price covers the bundle. Tap its tag for a fair price."),
            new Tip(BentoRegistry.REGISTER.get().asItem(),"At the till","Click the till when a buyer arrives. Give exact change or hire a cashier.")),
        new Chapter("Shop links",
            new Tip(BentoRegistry.CRATE.get().asItem(),"One shelf, one till","Nearest till wins, even through walls. Range is 12 across and 4 up or down."),
            new Tip(BentoRegistry.GUIDE_ICON.get(),"Assign a shelf","As owner, sneak-use this book on a register, then on a shelf within 60 seconds."),
            new Tip(Items.SHEARS,"Check or reset","Sneak-use this book on a shelf to check its till. Repeat the link to reset.")),
        new Chapter("Dining",
            new Tip(BentoRegistry.TABLE.get().asItem(),"Set the tables","Place chairs beside tables. Hang a menu board within 12 blocks of the till."),
            new Tip(BentoRegistry.MENU_BOARD.get().asItem(),"Plan the menu","Open Browse and search by dish or mod. Click to list a dish. No food is used."),
            new Tip(BentoRegistry.COUNTER.get().asItem(),"Serve the order","Read the order bubble. Right-click the guest with the dish or let a waiter serve.")),
        new Chapter("Kitchen",
            new Tip(BentoRegistry.MENU_BOARD.get().asItem(),"Edit the board","Right-click a dish to remove it. Pair two boards side by side for 18 slots."),
            new Tip(BentoRegistry.COUNTER.get().asItem(),"Fill the counter","Waiters take matching orders from these 18 slots. Use shelves for direct sales."),
            new Tip(BentoRegistry.CHAIR.get().asItem(),"Guest still waiting?","Check the exact dish. Use Add held to list a special variant for future orders.")),
        new Chapter("Staff",
            new Tip(Items.GOLD_INGOT,"Hire help","Keep 8 emeralds in the till per hire and 2 per worker for daily wages."),
            new Tip(Items.CLOCK,"Plan shifts","Choose Day, Night, 24 hr or Custom in Hours. Staff finish orders before leaving."),
            new Tip(Items.PLAYER_HEAD,"Invite a friend","Use Team to invite nearby players. Restrict access for a private shop.")),
        new Chapter("Growth",
            new Tip(Items.NETHER_STAR,"Win good reviews","Match cravings, serve quickly and keep stock ready. Click the star badge for details."),
            new Tip(Items.PAPER,"Review the day","Open Ledger to compare sales and wages. Leave wage money in the till."),
            new Tip(Items.BELL,"Collect milestones","Open Ledger > Goals for shop progress. See the Bento tab in Advancements."))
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
