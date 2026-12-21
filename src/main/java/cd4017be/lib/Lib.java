package cd4017be.lib;

import static net.neoforged.neoforge.common.NeoForge.EVENT_BUS;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cd4017be.api.grid.Link;
import cd4017be.lib.config.LibClient;
import cd4017be.lib.config.LibCommon;
import cd4017be.lib.config.LibServer;
import cd4017be.lib.network.GuiNetworkHandler;
import cd4017be.lib.network.NetworkHandler;
import cd4017be.lib.network.SyncNetworkHandler;
import cd4017be.lib.text.TooltipUtil;
import cd4017be.lib.tick.GateUpdater;
import cd4017be.lib.tileentity.SyncTileEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * @author CD4017BE */
@Mod(Lib.ID)
public class Lib {

	public static final String ID = "cd4017be_lib";
	/**whether we are in a modding development environment */
	public static final boolean DEV_DEBUG = !FMLLoader.isProduction();
	public static final Logger LOG = LogManager.getLogger(ID);
	public static final LibClient CFG_CLIENT = new LibClient();
	public static final LibCommon CFG_COMMON = new LibCommon();
	public static final LibServer CFG_SERVER = new LibServer();

	public static final CreativeModeTab CREATIVE_TAB = CreativeModeTab.builder()
		.title(Component.translatable("itemGroup." + ID))
		.icon(() -> new ItemStack(Content.assembler))
		.displayItems((params, output) -> {
			if (Content.energy_supp != null) output.accept(Content.energy_supp);
			if (Content.fluid_supp != null) output.accept(Content.fluid_supp);
			if (Content.item_supp != null) output.accept(Content.item_supp);
			if (Content.assembler != null) output.accept(Content.assembler);
			if (Content.grid != null) output.accept(Content.grid);
			if (Content.microblock != null) {
				output.accept(Content.microblock);
				output.accept(Content.microblock.of(net.minecraft.world.level.block.Blocks.STONE));
				output.accept(Content.microblock.of(net.minecraft.world.level.block.Blocks.OAK_PLANKS));
				output.accept(Content.microblock.of(net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK));
			}
		})
		.build();

	public Lib(IEventBus modBus) {
		modBus.register(this);
		modBus.addListener(Lib::buildCreativeTab);
		CFG_CLIENT.register(ID);
		CFG_COMMON.register(ID);
		CFG_SERVER.register(ID);
		EVENT_BUS.addListener(this::shutdown);
		EVENT_BUS.addListener(this::onServerStarted);
		EVENT_BUS.register(GateUpdater.class);
		NetworkHandler.register(modBus);
		GuiNetworkHandler.register();
		// provisional packet chain threshold; corrected once the config is loaded
		SyncNetworkHandler.register(255);
	}

	@SubscribeEvent
	void setup(FMLCommonSetupEvent event) {
		// config values are read after the config is loaded (see onServerStarted)
	}

	void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
//		if (!CFG_COMMON.spec.isLoaded()) return;
		SyncNetworkHandler.updateMaxPacketSize(CFG_COMMON.packet_chain_threshold.get());
		double d = CFG_SERVER.clientSyncDst.get();
		SyncTileEntity.CLIENT_RANGE = d * d;
		d += CFG_SERVER.serverSyncDst.get();
		SyncTileEntity.SERVER_RANGE = d * d;
	}

	/**Restores the old {@code getCreativeTabs()} behavior for items that registered an extra tab.*/
	private static void buildCreativeTab(BuildCreativeModeTabContentsEvent ev) {
		net.minecraft.core.registries.BuiltInRegistries.ITEM.forEach(item -> {
			if (item instanceof cd4017be.lib.item.DocumentedItem)
				((cd4017be.lib.item.DocumentedItem)item).fillCreativeTab(ev.getTab(), ev::accept);
		});
	}

	void shutdown(ServerStoppedEvent event) {
		Link.clear();
		if (TooltipUtil.editor != null)
			TooltipUtil.editor.save();
	}

	public static ResourceLocation rl(String path) {
		return ResourceLocation.fromNamespaceAndPath(ID, path);
	}

}
