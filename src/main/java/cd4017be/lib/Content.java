package cd4017be.lib;

import static cd4017be.lib.Lib.CREATIVE_TAB;
import static cd4017be.lib.Lib.rl;
import static cd4017be.lib.block.BlockTE.flags;

import cd4017be.api.grid.GridPart;
import cd4017be.lib.block.BlockGrid;
import cd4017be.lib.block.BlockTE;
import cd4017be.lib.container.*;
import cd4017be.lib.item.*;
import cd4017be.lib.render.te.GridTER;
import cd4017be.lib.text.TooltipEditor;
import cd4017be.lib.tileentity.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import cd4017be.lib.render.GridModels;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Registers all added game content.
 * Elements that belong to the same feature typically use the same registry name
 * so they are differentiated by case to avoid variable name conflicts:<br>
 * Block -> ALL_UPPERCASE<br>
 * Item -> all_lowercase<br>
 * TileEntity -> stored in {@link BlockTE#tileType}<br>
 * MenuType -> fIRST_LOWERCASE_REMAINING_UPPERCASE
 * @author CD4017BE */
@EventBusSubscriber(modid = Lib.ID, bus = Bus.MOD)
public class Content {

	public static BlockTE<EnergySupply> ENERGY_SUPP;
	public static BlockTE<FluidSupply> FLUID_SUPP;
	public static BlockTE<ItemSupply> ITEM_SUPP;
	public static BlockTE<Assembler> ASSEMBLER;
	public static BlockGrid GRID, GRID1;

	public static Item energy_supp, item_supp, fluid_supp, assembler;
	public static GridHostItem grid;
	public static MicroBlockItem microblock;

	/** alternate BlockEntityType for Grid to enable dynamic rendering */
	public static BlockEntityType<Grid> GRID_TER;

	static {
		cd4017be.lib.network.BendKeyHandler.register();
	}

	public static MenuType<ContainerEnergySupply> eNERGY_SUPP;
	public static MenuType<ContainerItemSupply> iTEM_SUPP;
	public static MenuType<ContainerFluidSupply> fLUID_SUPP;
	public static MenuType<ContainerAssembler> aSSEMBLER;
	public static MenuType<ContainerGrid> gRID;

	@SubscribeEvent
	public static void registerBlocks(RegisterEvent ev) {
		ev.register(Registries.BLOCK, helper -> {
			Properties pc = Properties.of()
				.strength(-1F, Float.POSITIVE_INFINITY)
				.noLootTable().sound(SoundType.ANVIL);
			Properties p = Properties.of().strength(1.5F);
			ENERGY_SUPP = new BlockTE<>(pc, flags(EnergySupply.class));
			FLUID_SUPP = new BlockTE<>(pc, flags(FluidSupply.class));
			ITEM_SUPP = new BlockTE<>(pc, flags(ItemSupply.class));
			ASSEMBLER = new BlockTE<>(p, flags(Assembler.class));
			GRID = new BlockGrid(Properties.of().strength(1.25F).noOcclusion().dynamicShape());
			GRID1 = new BlockGrid(Properties.of().strength(1.5F).dynamicShape());
			helper.register(rl("energy_supp"), ENERGY_SUPP);
			helper.register(rl("fluid_supp"), FLUID_SUPP);
			helper.register(rl("item_supp"), ITEM_SUPP);
			helper.register(rl("assembler"), ASSEMBLER);
			helper.register(rl("grid"), GRID);
			helper.register(rl("grid1"), GRID1);
			GridPart.GRID_HOST_BLOCK = GRID.defaultBlockState();
		});
	}

	@SubscribeEvent
	public static void registerCreativeTabs(RegisterEvent ev) {
		ev.register(Registries.CREATIVE_MODE_TAB, helper ->
			helper.register(rl("creative_tab"), cd4017be.lib.Lib.CREATIVE_TAB));
	}

	@SubscribeEvent
	public static void registerItems(RegisterEvent ev) {
		ev.register(Registries.ITEM, helper -> {
			energy_supp = new DocumentedBlockItem(ENERGY_SUPP, new Item.Properties());
			fluid_supp = new DocumentedBlockItem(FLUID_SUPP, new Item.Properties());
			item_supp = new DocumentedBlockItem(ITEM_SUPP, new Item.Properties());
			assembler = new DocumentedBlockItem(ASSEMBLER, new Item.Properties());
			grid = new GridHostItem(GRID, new Item.Properties());
			microblock = new MicroBlockItem(new Item.Properties());
			helper.register(rl("energy_supp"), energy_supp);
			helper.register(rl("fluid_supp"), fluid_supp);
			helper.register(rl("item_supp"), item_supp);
			helper.register(rl("assembler"), assembler);
			helper.register(rl("grid"), grid);
			helper.register(rl("microblock"), microblock);
		});
	}

	@SubscribeEvent
	public static void registerTileEntities(RegisterEvent ev) {
		ev.register(Registries.BLOCK_ENTITY_TYPE, helper -> {
			helper.register(rl("energy_supp"), ENERGY_SUPP.makeTEType("energy_supp", EnergySupply::new));
			helper.register(rl("fluid_supp"), FLUID_SUPP.makeTEType("fluid_supp", FluidSupply::new));
			helper.register(rl("item_supp"), ITEM_SUPP.makeTEType("item_supp", ItemSupply::new));
			helper.register(rl("assembler"), ASSEMBLER.makeTEType("assembler", Assembler::new));
			helper.register(rl("grid"), BlockTE.makeTEType("grid", Grid::new, GRID, GRID1));
			GRID_TER = BlockTE.makeTEType("grid_ter",
				(type, pos, state) -> new Grid(type, pos, state), GRID, GRID1);
			helper.register(rl("grid_ter"), GRID_TER);
		});
	}

	@SubscribeEvent
	public static void registerContainers(RegisterEvent ev) {
		ev.register(Registries.MENU, helper -> {
			eNERGY_SUPP = IMenuTypeExtension.create(ContainerEnergySupply::new);
			iTEM_SUPP = IMenuTypeExtension.create(ContainerItemSupply::new);
			fLUID_SUPP = IMenuTypeExtension.create(ContainerFluidSupply::new);
			aSSEMBLER = IMenuTypeExtension.create(ContainerAssembler::new);
			gRID = IMenuTypeExtension.create(ContainerGrid::new);
			helper.register(rl("energy_supp"), eNERGY_SUPP);
			helper.register(rl("item_supp"), iTEM_SUPP);
			helper.register(rl("fluid_supp"), fLUID_SUPP);
			helper.register(rl("assembler"), aSSEMBLER);
			helper.register(rl("grid"), gRID);
		});
	}

	@SubscribeEvent
	public static void registerCapabilities(RegisterCapabilitiesEvent ev) {
		ev.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ENERGY_SUPP.tileType, (be, side) -> be);
		ev.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FLUID_SUPP.tileType, (be, side) -> be);
		ev.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ITEM_SUPP.tileType, (be, side) -> be.handler(side));
		ev.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ASSEMBLER.tileType, (be, side) -> be.handler(side));
	}

	@SubscribeEvent
	@OnlyIn(Dist.CLIENT)
	public static void registerScreens(RegisterMenuScreensEvent ev) {
		ev.register(eNERGY_SUPP, ContainerEnergySupply::setupGui);
		ev.register(iTEM_SUPP, ContainerItemSupply::setupGui);
		ev.register(fLUID_SUPP, ContainerFluidSupply::setupGui);
		ev.register(aSSEMBLER, ContainerAssembler::setupGui);
		ev.register(gRID, ContainerGrid::setupGui);
	}

	@SubscribeEvent
	@OnlyIn(Dist.CLIENT)
	public static void setupClient(FMLClientSetupEvent ev) {
		TooltipEditor.init();
		BlockEntityRenderers.register(GRID.tileType, GridTER::new);
		BlockEntityRenderers.register(GRID_TER, GridTER::new);
	}

	@SubscribeEvent
	@OnlyIn(Dist.CLIENT)
	public static void registerModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional ev) {
		for (ResourceLocation loc : GridModels.PORTS)
			ev.register(net.minecraft.client.resources.model.ModelResourceLocation.standalone(loc));
	}

}
