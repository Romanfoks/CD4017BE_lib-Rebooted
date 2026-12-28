package cd4017be.lib.network;

import cd4017be.lib.Lib;
import cd4017be.lib.tick.ServerBendState;
import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**Network handler for sending the client-side bend key state to the server. */
public class BendKeyHandler extends NetworkHandler {

	private static BendKeyHandler instance;

	public BendKeyHandler() {
		super(Lib.rl("bend_key"));
		instance = this;
	}

	@Override
	public void handlePlayerPacket(FriendlyByteBuf pkt, ServerPlayer player) {
		boolean bend = pkt.readBoolean();
		ServerBendState.setBend(player.getUUID(), bend);
	}

	@Override
	public void handleServerPacket(FriendlyByteBuf pkt) {}

	@Override
	protected String version() {
		return "1";
	}

	@OnlyIn(Dist.CLIENT)
	public static void sendBend(boolean bend) {
		if (instance == null) return;
		FriendlyByteBuf pkt = new FriendlyByteBuf(Unpooled.buffer());
		pkt.writeBoolean(bend);
		instance.sendToServer(pkt);
	}

	public static void register() {
		if (instance == null) new BendKeyHandler();
	}
}
