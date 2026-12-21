package cd4017be.lib.network;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;

import cd4017be.lib.Lib;
import cd4017be.lib.util.DimPos;
import io.netty.buffer.Unpooled;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/**
 * @author CD4017BE
 */
public abstract class NetworkHandler implements IServerPacketReceiver, IPlayerPacketReceiver {

	private static final long LOG_INTERVAL = 1000;
	public static final Marker NETWORK = MarkerManager.getMarker("Network");
	private static final CustomPacketPayload.Type<RawPayload> PAYLOAD_TYPE
		= new CustomPacketPayload.Type<>(Lib.rl("raw"));
	private static final StreamCodec<RegistryFriendlyByteBuf, RawPayload> PAYLOAD_CODEC
		= new StreamCodec<>() {
			@Override
			public RawPayload decode(RegistryFriendlyByteBuf buf) {
				return new RawPayload(buf.readResourceLocation(), buf.readByteArray());
			}
			@Override
			public void encode(RegistryFriendlyByteBuf buf, RawPayload payload) {
				buf.writeResourceLocation(payload.channel);
				buf.writeByteArray(payload.data);
			}
		};
	private static final Map<ResourceLocation, NetworkHandler> HANDLERS = new HashMap<>();
	private static final List<NetworkHandler> ALL = new ArrayList<>();

	/** Generic raw payload carrying the legacy per-channel data. */
	public record RawPayload(ResourceLocation channel, byte[] data) implements CustomPacketPayload {
		@Override
		public Type<? extends CustomPacketPayload> type() { return PAYLOAD_TYPE; }
	}

	public final ResourceLocation channel;

	private long lastErr;
	private int errCount;

	protected NetworkHandler(ResourceLocation channel) {
		this.channel = channel;
		HANDLERS.put(channel, this);
		ALL.add(this);
	}

	/** Register the single modded payload with NeoForge and connect all handlers. */
	public static void register(IEventBus modBus) {
		modBus.addListener(NetworkHandler::registerPayload);
	}

	private static void registerPayload(RegisterPayloadHandlersEvent event) {
		PayloadRegistrar reg = event.registrar("1.0.0");
		reg.playBidirectional(PAYLOAD_TYPE, PAYLOAD_CODEC, NetworkHandler::handlePayload);
	}

	private static void handlePayload(RawPayload payload, IPayloadContext context) {
		NetworkHandler h = HANDLERS.get(payload.channel());
		if (h == null) return;
		Player player = context.player();
		RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(
			Unpooled.wrappedBuffer(payload.data()),
			player != null ? player.registryAccess()
				: net.minecraft.core.RegistryAccess.EMPTY
		);
		try {
			if (player instanceof ServerPlayer sp) h.handlePlayerPacket(buf, sp);
			else h.handleServerPacket(buf);
		} catch (Exception e) {
			h.logError(buf, player == null ? "SERVER" : player.getName().getString(), e);
		}
	}

	protected abstract String version();

	protected boolean acceptClient(String version) { return version().equals(version); }

	protected boolean acceptServer(String version) { return version().equals(version); }

	protected void logError(FriendlyByteBuf buf, String source, Exception e) {
		long t = System.currentTimeMillis();
		if (t - lastErr < LOG_INTERVAL) errCount++;
		else {
			lastErr = t;
			if (errCount > 0) {
				Lib.LOG.error(NETWORK, "suppressed {} additional packet processing errors within the last {}ms", errCount, t - lastErr);
				errCount = 0;
			}
			StringBuilder sb = new StringBuilder("failed processing packet from ").append(source).append(" @").append(channel).append(": \n");
			printPacketData(sb, buf);
			Lib.LOG.error(NETWORK, sb, e);
		}
	}

	public static void printPacketData(StringBuilder sb, FriendlyByteBuf p) {
		int r = p.readerIndex(), l = p.writerIndex();
		sb.append("read ").append(r).append(" of ").append(l).append(" bytes [");
		for (int i = 0; i < l; i++)
			sb.append(String.format("%02X ", p.getUnsignedByte(i)));
		sb.setCharAt(sb.length() - 1, ']');
	}

	private RawPayload payload(FriendlyByteBuf data) {
		byte[] bytes = new byte[data.readableBytes()];
		data.getBytes(data.readerIndex(), bytes);
		return new RawPayload(channel, bytes);
	}

	public Packet<?> packet2C(FriendlyByteBuf data) {
		return new ClientboundCustomPayloadPacket(payload(data));
	}

	/** send a the given packet from client to the server
	 * @param pkt payload
	 */
	@OnlyIn(Dist.CLIENT)
	public void sendToServer(FriendlyByteBuf pkt) {
		PacketDistributor.sendToServer(payload(pkt));
	}

	/** send a the given packet from server to a player's client
	 * @param pkt payload
	 * @param player receiver
	 */
	public void sendToPlayer(FriendlyByteBuf pkt, ServerPlayer player) {
		PacketDistributor.sendToPlayer(player, payload(pkt));
	}

	/** send a the given packet from server to a multiple players' clients
	 * @param pkt payload
	 * @param players receivers
	 */
	public void sendToPlayers(FriendlyByteBuf pkt, Collection<ServerPlayer> players) {
		RawPayload p = payload(pkt);
		for (ServerPlayer player : players)
			PacketDistributor.sendToPlayer(player, p);
	}

	/** send a the given packet from server to all players that stand within given range
	 * @param pkt payload
	 * @param pos target location
	 * @param range [m] maximum (straight) distance away
	 */
	public void sendToAllNear(FriendlyByteBuf pkt, DimPos pos, double range) {
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		if (server == null) return;
		PacketDistributor.sendToPlayersNear(
			server.getLevel(pos.dim), null,
			pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
			range, payload(pkt)
		);
	}

}
