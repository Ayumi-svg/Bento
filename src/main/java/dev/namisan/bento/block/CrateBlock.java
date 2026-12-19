package dev.namisan.bento.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.BaseEntityBlock;

/** Two-tier market stall crate. Sells like a shelf. */
public class CrateBlock extends ShelfBlock {
    public static final MapCodec<CrateBlock> CODEC = simpleCodec(CrateBlock::new);
    public CrateBlock(Properties p) { super(p, Variant.CRATE); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
}
