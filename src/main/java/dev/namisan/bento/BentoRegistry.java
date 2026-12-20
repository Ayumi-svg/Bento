package dev.namisan.bento;

import dev.namisan.bento.block.*;
import dev.namisan.bento.entity.CustomerEntity;
import dev.namisan.bento.entity.SeatEntity;
import dev.namisan.bento.entity.StaffEntity;
import dev.namisan.bento.menu.CounterMenu;
import dev.namisan.bento.menu.ShelfMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Function;

public final class BentoRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Bento.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Bento.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Bento.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Bento.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Bento.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Bento.MODID);

    private static BlockBehaviour.Properties wood() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(2.0f, 3.0f).sound(SoundType.WOOD).noOcclusion();
    }

    private static <B extends Block> DeferredBlock<B> block(String name, Function<BlockBehaviour.Properties, B> f) {
        DeferredBlock<B> b = BLOCKS.register(name, () -> f.apply(wood()));
        ITEMS.register(name, () -> new BlockItem(b.get(), new Item.Properties()));
        return b;
    }

    public static final DeferredBlock<RegisterBlock> REGISTER = BLOCKS.register("cash_register", () -> new RegisterBlock(wood()));
    static { ITEMS.register("cash_register", () -> new dev.namisan.bento.block.RegisterItem(REGISTER.get(), new Item.Properties().stacksTo(1))); }
    public static final DeferredBlock<ShelfBlock> SHELF = block("display_shelf", ShelfBlock::new);
    public static final DeferredBlock<CounterBlock> COUNTER = block("serving_counter", CounterBlock::new);
    public static final DeferredBlock<CrateBlock> CRATE = block("market_crate", CrateBlock::new);
    public static final DeferredBlock<PastryCaseBlock> CASE = block("pastry_case", PastryCaseBlock::new);
    public static final DeferredBlock<MenuBoardBlock> MENU_BOARD = block("menu_board", MenuBoardBlock::new);
    public static final DeferredBlock<ShopSignBlock> SIGN = block("shop_sign", ShopSignBlock::new);
    public static final DeferredBlock<TableBlock> TABLE = block("dining_table", TableBlock::new);
    public static final DeferredBlock<ChairBlock> CHAIR = block("dining_chair", ChairBlock::new);

    @SuppressWarnings("DataFlowIssue")
    // Same gameplay and block entity types for each timber finish.
    private record Finish(DeferredBlock<RegisterBlock> till, DeferredBlock<ShelfBlock> shelf,
            DeferredBlock<CounterBlock> counter, DeferredBlock<CrateBlock> crate, DeferredBlock<PastryCaseBlock> pastry,
            DeferredBlock<MenuBoardBlock> board, DeferredBlock<ShopSignBlock> sign,
            DeferredBlock<TableBlock> table, DeferredBlock<ChairBlock> chair) {
        static Finish create(String prefix) {
            var till=BLOCKS.register(prefix+"cash_register",()->new RegisterBlock(wood()));
            ITEMS.register(prefix+"cash_register",()->new RegisterItem(till.get(),new Item.Properties().stacksTo(1)));
            return new Finish(till,block(prefix+"display_shelf",ShelfBlock::new),block(prefix+"serving_counter",CounterBlock::new),
                block(prefix+"market_crate",CrateBlock::new),block(prefix+"pastry_case",PastryCaseBlock::new),
                block(prefix+"menu_board",MenuBoardBlock::new),block(prefix+"shop_sign",ShopSignBlock::new),
                block(prefix+"dining_table",TableBlock::new),block(prefix+"dining_chair",ChairBlock::new));
        }

        void display(BuildCreativeModeTabContentsEvent e) {
            e.accept(till.get()); e.accept(shelf.get()); e.accept(counter.get());
            e.accept(crate.get()); e.accept(pastry.get()); e.accept(board.get());
            e.accept(sign.get()); e.accept(table.get()); e.accept(chair.get());
        }
    }
    private static final Finish SAGE=Finish.create("sage_"), WINE=Finish.create("wine_");
    public static final net.neoforged.neoforge.registries.DeferredItem<Item> GUIDE_ICON =
            ITEMS.register("guidebook", () -> new GuidebookItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RegisterBlockEntity>> REGISTER_BE =
            BLOCK_ENTITIES.register("cash_register", () -> BlockEntityType.Builder.of(RegisterBlockEntity::new, REGISTER.get(), SAGE.till.get(), WINE.till.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShelfBlockEntity>> SHELF_BE =
            BLOCK_ENTITIES.register("display_shelf", () -> BlockEntityType.Builder.of(ShelfBlockEntity::new, SHELF.get(), CRATE.get(), CASE.get(), SAGE.shelf.get(), SAGE.crate.get(), SAGE.pastry.get(), WINE.shelf.get(), WINE.crate.get(), WINE.pastry.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MenuBoardBlockEntity>> MENU_BOARD_BE =
            BLOCK_ENTITIES.register("menu_board", () -> BlockEntityType.Builder.of(MenuBoardBlockEntity::new, MENU_BOARD.get(), SAGE.board.get(), WINE.board.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CounterBlockEntity>> COUNTER_BE =
            BLOCK_ENTITIES.register("serving_counter", () -> BlockEntityType.Builder.of(CounterBlockEntity::new, COUNTER.get(), SAGE.counter.get(), WINE.counter.get()).build(null));

    public static final DeferredHolder<EntityType<?>, EntityType<CustomerEntity>> CUSTOMER = ENTITIES.register("customer",
            () -> EntityType.Builder.<CustomerEntity>of(CustomerEntity::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build("bento:customer"));
    public static final DeferredHolder<EntityType<?>, EntityType<StaffEntity>> STAFF = ENTITIES.register("staff",
            () -> EntityType.Builder.<StaffEntity>of(StaffEntity::new, MobCategory.MISC).sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build("bento:staff"));
    public static final DeferredHolder<EntityType<?>, EntityType<SeatEntity>> SEAT = ENTITIES.register("seat",
            () -> EntityType.Builder.<SeatEntity>of(SeatEntity::new, MobCategory.MISC).sized(0.25f, 0.05f).noSummon().clientTrackingRange(10).build("bento:seat"));

    public static final DeferredHolder<MenuType<?>, MenuType<ShelfMenu>> SHELF_MENU = MENUS.register("display_shelf",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new ShelfMenu(id, inv, buf.readBlockPos())));
    public static final DeferredHolder<MenuType<?>, MenuType<CounterMenu>> COUNTER_MENU = MENUS.register("serving_counter",
            () -> IMenuTypeExtension.create((id, inv, buf) -> new CounterMenu(id, inv, buf.readBlockPos())));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("bento", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.bento"))
            .icon(() -> new ItemStack(GUIDE_ICON.get()))
            .build());

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        TABS.register(bus);
    }

    static void attributes(EntityAttributeCreationEvent e) {
        var attrs = PathfinderMob.createMobAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.MAX_HEALTH, 20.0)
                .build();
        e.put(CUSTOMER.get(), attrs);
        e.put(STAFF.get(), attrs);
    }

    static void tabContents(BuildCreativeModeTabContentsEvent e) {
        if (e.getTab() == TAB.get()) {
            e.accept(REGISTER.get());
            e.accept(GUIDE_ICON.get());
            e.accept(SHELF.get());
            e.accept(COUNTER.get());
            e.accept(CRATE.get());
            e.accept(CASE.get());
            e.accept(MENU_BOARD.get());
            e.accept(SIGN.get());
            e.accept(TABLE.get());
            e.accept(CHAIR.get());
            SAGE.display(e);
            WINE.display(e);
        }
    }

    private BentoRegistry() {}
}
