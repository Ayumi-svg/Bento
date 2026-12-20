package dev.namisan.bento;

import dev.namisan.bento.block.ShopLinks;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class GuidebookItem extends Item {
    public GuidebookItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if(level.isClientSide) dev.namisan.bento.client.ClientHooks.openGuide();
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        Player player=context.getPlayer();
        if(player==null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        if(player instanceof ServerPlayer sp && sp.mayBuild())
            sp.displayClientMessage(Component.literal(ShopLinks.use(sp,context.getClickedPos())),true);
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
