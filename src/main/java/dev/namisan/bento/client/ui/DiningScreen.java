package dev.namisan.bento.client.ui;

import dev.namisan.bento.block.MenuBoardBlockEntity;
import dev.namisan.bento.net.BentoNet;
import dev.namisan.bento.shop.Pricing;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.List;

public final class DiningScreen extends Screen {
    private static final int W=268,H=214,PAGE=36;
    private final BlockPos pos;
    private final long opened=Util.getMillis();
    private record Dish(ItemStack stack,int id,String search) {}
    private final List<Dish> catalogue=new ArrayList<>();
    private List<Dish> results=List.of();
    private String query="";
    private int x,y,page;
    private boolean browse,indexed;
    private EditBox search;
    private CozyButton previous,next,held,shuffle;

    public DiningScreen(BlockPos pos) {
        super(Component.literal("Menu Board"));
        this.pos=pos;
    }

    private MenuBoardBlockEntity board() {
        return minecraft.level!=null && minecraft.level.getBlockEntity(pos) instanceof MenuBoardBlockEntity b?b:null;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if(board()==null || minecraft.player.distanceToSqr(pos.getCenter())>64) onClose();
    }

    private void index() {
        if(indexed) return;
        for(var item:BuiltInRegistries.ITEM) {
            var stack=item.getDefaultInstance();
            if(stack.isEmpty() || !stack.isItemEnabled(minecraft.level.enabledFeatures()) || !Pricing.isServable(stack)) continue;
            var id=BuiltInRegistries.ITEM.getKey(item).toString();
            catalogue.add(new Dish(stack,BuiltInRegistries.ITEM.getId(item),stack.getHoverName().getString().toLowerCase(Locale.ROOT)+" "+id));
        }
        catalogue.sort(Comparator.comparing(Dish::search));
        indexed=true;
    }

    private void filter(String text) {
        query=text;
        String key=text.strip().toLowerCase(Locale.ROOT);
        results=catalogue.stream().filter(d->d.search.contains(key)).toList();
        page=0;
    }

    private void send(int action,String arg) {
        PacketDistributor.sendToServer(new BentoNet.ShopAction(pos,action,arg));
    }

    private CozyButton button(int dx,int dy,int w,String label,CozyButton.Style style,Runnable action) {
        return addRenderableWidget(new CozyButton(x+dx,y+dy,w,19,Component.literal(label),style,action));
    }

    private void toggle() { browse=!browse; rebuildWidgets(); }

    @Override protected void init() {
        x=(width-W)/2;
        y=(height-H)/2;
        button(178,10,78,browse?"Menu":"Browse",CozyButton.Style.GOLD,this::toggle)
            .icon(new ItemStack(browse?Items.WRITABLE_BOOK:Items.SPYGLASS));
        button(183,184,73,"Done",CozyButton.Style.GREEN,this::onClose);
        if(browse) {
            index();
            search=addRenderableWidget(new EditBox(font,x+16,y+40,236,16,Component.literal("Find food")));
            search.setHint(Component.literal("Search by dish or mod..."));
            search.setValue(query);
            filter(query);
            search.setResponder(this::filter);
            setInitialFocus(search);
            previous=button(12,184,32,"<",CozyButton.Style.CREAM,()->page--);
            next=button(137,184,32,">",CozyButton.Style.CREAM,()->page++);
        } else {
            held=button(12,184,92,"Add held",CozyButton.Style.STEEL,()->send(-2,""));
            held.iconGap=4;
            shuffle=button(109,184,69,"Shuffle",CozyButton.Style.CREAM,()->send(-1,""));
        }
    }

    private int cell(double mx,double my) {
        int col=(int)Math.floor((mx-x-17)/26),row=(int)Math.floor((my-y-(browse?63:53))/26);
        return col<0 || col>=9 || row<0 || row>=(browse?4:2)?-1:row*9+col;
    }

    private boolean listed(List<MenuBoardBlockEntity.Entry> entries,ItemStack s) {
        return entries.stream().anyMatch(e->ItemStack.isSameItemSameComponents(e.item(),s));
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        if(super.mouseClicked(mx,my,button)) return true;
        int i=cell(mx,my);
        var b=board();
        if(i<0 || b==null) return false;
        var view=b.spread();
        var entries=view.entries();
        if(browse && button==0 && page*PAGE+i<results.size() && entries.size()<view.capacity()) {
            var d=results.get(page*PAGE+i);
            if(!listed(entries,d.stack)) { send(-3,Integer.toString(d.id)); UiPops.press(); }
        } else if(!browse && button==1 && i<entries.size()) {
            send(-4-i,view.stamp());
            UiPops.press();
        } else if(!browse && button==0 && i>=entries.size() && i<view.capacity()) toggle();
        return true;
    }

    private final ItemStack book=new ItemStack(Items.WRITABLE_BOOK);
    private final ItemStack meal=new ItemStack(Items.MUSHROOM_STEW);

    private void tipRow(GuiGraphics g,int top,int fill,int ink,ItemStack icon,String title,String detail) {
        int left=x+17, row=y+top;
        Cozy.round(g,left,row,234,28,fill);
        Cozy.round(g,left+4,row+4,20,20,Cozy.CREAM_HI);
        g.renderItem(icon,left+6,row+6);
        Cozy.text(g,font,title,left+29,row+4,ink);
        Cozy.text(g,font,detail,left+29,row+16,Cozy.TEXT);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float pt) {
        var b=board();
        if(b==null) return;
        var view=b.spread();
        var entries=view.entries();
        int size=entries.size(),cap=view.capacity();
        renderTransparentBackground(g);
        g.pose().pushPose();
        Cozy.popIn(g,opened,x+W/2,y+H/2);
        Cozy.wood(g,x,y,W,H);
        g.renderItem(new ItemStack(browse?Items.APPLE:Items.WRITABLE_BOOK),x+12,y+11);
        Cozy.title(g,font,browse?"Browse":"Menu Board",x+33,y+15);
        Cozy.center(g,font,size+" of "+cap,x+141,y+15,Cozy.CREAM_HI);
        Cozy.card(g,x+10,y+34,W-20,144);
        if(browse) {
            previous.active=page>0;
            next.active=(page+1)*PAGE<results.size();
            Cozy.center(g,font,(page+1)+" of "+Math.max(1,(results.size()+PAGE-1)/PAGE),x+90,y+190,Cozy.CREAM_HI);
            if(results.isEmpty()) Cozy.center(g,font,"No dishes found",x+134,y+106,Cozy.TEXT_SOFT);
        } else {
            var hand=minecraft.player.getMainHandItem();
            held.active=size<cap && !hand.isEmpty() && Pricing.isServable(hand) && !listed(entries,hand);
            held.icon(hand.isEmpty()?new ItemStack(Items.BOWL):hand);
            shuffle.active=size>1;
            Cozy.text(g,font,view.wide()?"Double board":"Single board",x+20,y+41,Cozy.TEXT);
            Cozy.text(g,font,"Right-click to remove",x+248-font.width("Right-click to remove"),y+41,Cozy.TEXT_SOFT);
            if(!view.wide()) Cozy.center(g,font,"Pair two boards for 18 dishes",x+134,y+89,Cozy.TEXT_SOFT);
            tipRow(g,111,0xffd5e6cd,0xff275d49,book,"List a dish","Browse or add held food at no cost.");
            tipRow(g,143,0xffffdfaa,0xff86411f,meal,"Serve an order","Use the counter or serve by hand.");
        }
        int hover=cell(mx,my);
        if(hover>=0 && hover<(browse?results.size()-page*PAGE:cap)) UiPops.hover(x+hover%9*26,y+hover/9*26,true);
        ItemStack tip=ItemStack.EMPTY;
        for(int i=0;i<(browse?Math.min(PAGE,results.size()-page*PAGE):cap);i++) {
            int sx=x+18+i%9*26,sy=y+(browse?64:54)+i/9*26;
            var s=browse?results.get(page*PAGE+i).stack:i<size?entries.get(i).item():ItemStack.EMPTY;
            boolean chosen=browse && listed(entries,s);
            Cozy.round(g,sx,sy,24,24,hover==i?Cozy.GOLD:chosen?Cozy.GREEN:Cozy.CREAM_LO);
            Cozy.round(g,sx+1,sy+1,22,22,chosen?0xffc6e8ac:Cozy.CREAM_HI);
            if(s.isEmpty()) Cozy.center(g,font,"+",sx+12,sy+8,Cozy.TEXT_SOFT);
            else g.renderItem(s,sx+4,sy+4);
            if(hover==i) tip=s;
        }
        for(var widget:renderables) widget.render(g,mx,my,pt);
        g.pose().popPose();
        if(!tip.isEmpty()) {
            String help=!browse?"Right-click to remove":listed(entries,tip)?"Already listed":size==cap?"Menu full":"Click to add";
            g.renderComponentTooltip(font,List.of(tip.getHoverName(),Component.literal("Base price: "+Pricing.mealPrice(tip)+" emeralds"),Component.literal(help)),mx,my);
        }
    }
}
