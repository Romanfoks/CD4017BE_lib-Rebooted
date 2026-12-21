package cd4017be.lib.render.model;

import cd4017be.lib.Lib;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/** Registers the custom model loaders used by the library's dynamic models.
 * @author CD4017BE */
@EventBusSubscriber(modid = Lib.ID, value = Dist.CLIENT)
public final class ModelLoaderRegistration {

	private ModelLoaderRegistration() {}

	@SubscribeEvent
	static void registerGeometryLoaders(ModelEvent.RegisterGeometryLoaders event) {
		event.register(Lib.rl("te"), TileEntityModel.Loader.INSTANCE);
		event.register(Lib.rl("rcp"), ScriptModel.Loader.INSTANCE);
	}

	@SubscribeEvent
	static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
		event.registerReloadListener(TileEntityModel.Loader.INSTANCE);
		event.registerReloadListener(ScriptModel.Loader.INSTANCE);
	}

}
