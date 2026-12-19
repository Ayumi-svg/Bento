package dev.namisan.bento.client.ui;

import dev.namisan.bento.block.RegisterBlockEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.function.Consumer;

final class RenameScreen extends Screen {
    private final ShopScreen parent;
    private final Consumer<String> save;
    private final String initial;
    private EditBox input;
    private int x,y;
    RenameScreen(ShopScreen parent,String initial,Consumer<String> save) {
        super(Component.literal("Rename shop"));
        this.parent=parent;
        this.initial=initial;
        this.save=save;
    }
    @Override protected void init() {
        x=(width-254)/2;
        y=(height-124)/2;
        String draft=input==null ? initial : input.getValue();
        input=new EditBox(font,x+20,y+43,214,14,Component.literal("Shop name"));
        input.setMaxLength(32);
        input.setBordered(false);
        input.setTextColor(Cozy.CREAM_HI);
        input.setFilter(RegisterBlockEntity::validShopName);
        input.setValue(draft);
        input.setHint(Component.literal("Default shop name").withStyle(net.minecraft.ChatFormatting.GRAY));
        addRenderableWidget(input);
        setInitialFocus(input);
        addRenderableWidget(new CozyButton(x+12,y+94,69,19,Component.literal("Default"),CozyButton.Style.CREAM,()->{
            input.setValue(""); setFocused(input);
        }));
        addRenderableWidget(new CozyButton(x+91,y+94,69,19,Component.literal("Cancel"),CozyButton.Style.WOOD,this::onClose));
        addRenderableWidget(new CozyButton(x+164,y+94,78,19,Component.literal("Save"),CozyButton.Style.GREEN,this::submit));
    }
    private void submit() {
        String name=input.getValue().strip();
        onClose();
        save.accept(name);
    }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(input.isFocused() && (key==257 || key==335)) { submit(); return true; }
        return super.keyPressed(key,scan,mods);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float pt) {
        renderTransparentBackground(g);
        Cozy.wood(g,x,y,254,124);
        g.renderItem(new ItemStack(Items.NAME_TAG),x+11,y+7);
        Cozy.title(g,font,"Rename shop",x+32,y+11);
        String count=(32-input.getValue().length())+" left";
        Cozy.text(g,font,count,x+241-font.width(count),y+11,Cozy.CREAM);
        Cozy.card(g,x+9,y+29,236,56);
        Cozy.well(g,x+15,y+36,224,22,Cozy.WOOD_DEEP);
        Cozy.gem(g,x+17,y+67);
        Cozy.text(g,font,"Leave blank to use the default name.",x+28,y+66,Cozy.TEXT_SOFT);
        for(var widget:renderables) widget.render(g,mx,my,pt);
    }
}
