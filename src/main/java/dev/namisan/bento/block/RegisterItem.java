package dev.namisan.bento.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** A packed-up shop: the register keeps everything when broken and shows it here. */
public class RegisterItem extends BlockItem {
    public RegisterItem(Block block, Properties p) { super(block, p); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        CustomData data = stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if (data == null) {
            lines.add(Component.literal("A brand-new shop. Place it where your cashier stands.").withStyle(ChatFormatting.GRAY));
            return;
        }
        CompoundTag t = data.copyTag();
        long life = t.getLong("Lifetime");
        int level = RegisterBlockEntity.levelFor(life);
        String owner = t.getString("OwnerName");
        lines.add(Component.literal("Packed-up shop" + (owner.isEmpty() ? "" : " (" + owner + ")")).withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal(RegisterBlockEntity.levelName(level) + " - " + String.format("%,d", life) + " earned all time").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Till: " + t.getInt("Till") + " emeralds").withStyle(ChatFormatting.GREEN));
        int staff = t.getList("Staff", 11).size();
        if (staff > 0) lines.add(Component.literal(staff + " staff waiting to get back to work").withStyle(ChatFormatting.GRAY));
    }
}
