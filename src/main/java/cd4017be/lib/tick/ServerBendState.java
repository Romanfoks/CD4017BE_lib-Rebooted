package cd4017be.lib.tick;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**Stores whether each player currently holds the bend key (client-authoritative). */
public class ServerBendState {

	private static final Map<UUID, Boolean> bendState = new ConcurrentHashMap<>();

	public static void setBend(UUID player, boolean bend) {
		bendState.put(player, bend);
	}

	public static boolean isBend(UUID player) {
		return bendState.getOrDefault(player, false);
	}

	public static void remove(UUID player) {
		bendState.remove(player);
	}
}
