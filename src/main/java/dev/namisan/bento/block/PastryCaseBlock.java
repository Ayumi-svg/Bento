package dev.namisan.bento.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.BaseEntityBlock;

/** Glass bakery case. Sells like a shelf. */
public class PastryCaseBlock extends ShelfBlock {
    public static final MapCodec<PastryCaseBlock> CODEC = simpleCodec(PastryCaseBlock::new);
    public PastryCaseBlock(Properties p) { super(p, Variant.CASE); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
}
