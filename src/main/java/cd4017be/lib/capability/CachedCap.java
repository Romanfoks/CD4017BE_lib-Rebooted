package cd4017be.lib.capability;

import static cd4017be.lib.util.Utils.getTileAt;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import org.jetbrains.annotations.Nullable;

/**
 * Lazy capability cache for a fixed neighbor position.
 * Re-resolves when invalidated or when first queried.
 */
public class CachedCap<T> implements Supplier<T> {

	protected final Level world;
	protected final BlockPos pos;
	protected final Direction side;
	protected final BlockCapability<T, @Nullable Direction> cap;
	protected final T fallback;
	protected T value;
	protected BlockCapabilityCache<T, @Nullable Direction> cache;
	protected boolean cacheInit;

	public CachedCap(Level world, BlockPos pos, Direction side, BlockCapability<T, @Nullable Direction> cap, T fallback) {
		this.fallback = fallback;
		this.cap = cap;
		this.world = world;
		this.pos = pos;
		this.side = side;
		this.value = fallback;
	}

	public void update() {
		if (value == fallback) {
			if (cacheInit && cache != null) {
				T t = cache.getCapability();
				value = t != null ? t : fallback;
			} else {
				resolve();
			}
		}
	}

	protected void resolve() {
		value = fallback;
		cache = null;
		cacheInit = world instanceof ServerLevel;
		if (world instanceof ServerLevel sl) {
			cache = BlockCapabilityCache.create(cap, sl, pos, side, () -> true, () -> value = fallback);
			T t = cache.getCapability();
			value = t != null ? t : fallback;
		} else {
			BlockEntity te = getTileAt(world, pos);
			if (te != null) {
				T t = world.getCapability(cap, pos, world.getBlockState(pos), te, side);
				if (t != null) value = t;
			}
		}
	}

	@Override
	public T get() {
		return value;
	}

}
