package cd4017be.lib.client;

import cd4017be.lib.Lib;
import cd4017be.lib.network.BendKeyHandler;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;

/**Client-side key binding for the wire bend mode. Sent to the server on state change. */
@EventBusSubscriber(modid = Lib.ID, bus = Bus.GAME, value = Dist.CLIENT)
public class ClientKeyBinds {

	public static KeyMapping bendKey;
	private static boolean lastBend = false;

	@SubscribeEvent
	public static void registerKeys(RegisterKeyMappingsEvent event) {
		bendKey = new KeyMapping(
			"key.rs_ctr2.bend_key",
			KeyConflictContext.IN_GAME,
			KeyModifier.NONE,
			InputConstants.Type.KEYSYM.getOrCreate(InputConstants.KEY_LALT),
			"key.category.rs_ctr2"
		);
		event.register(bendKey);
	}

	@SubscribeEvent
	public static void onClientTick(ClientTickEvent.Post event) {
		if (bendKey == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		boolean bend = bendKey.isDown();
		if (bend != lastBend) {
			lastBend = bend;
			BendKeyHandler.sendBend(bend);
		}
	}
}
