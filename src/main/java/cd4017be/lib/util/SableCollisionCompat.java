package cd4017be.lib.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.fml.ModList;

import cd4017be.lib.Lib;

/** Collision compatibility with {@code sable} sub-levels.
 * Uses reflection to avoid hard dependency on Sable Companion.
 * <p>
 * Disabled for Sable 2.0.7+ — API changed, {@code getContaining(Level, BlockPos)} not found.
 * Returns base shape without modification. */
public final class SableCollisionCompat {

	private SableCollisionCompat() {}

	/** @return whether the Sable mod is currently loaded */
	public static boolean isSableLoaded() {
		boolean loaded = ModList.get().isLoaded("sable");
		Lib.LOG.debug("[SableCollisionCompat] isSableLoaded={}", loaded);
		return loaded;
	}

	/**
	 * Add Sable sub-level bounding boxes as additional collision obstacles for the given position.
	 * <p>
	 * Currently returns {@code baseShape} unchanged — Sable 2.0.7 API does not expose
	 * {@code getContaining(Level, BlockPos)} on {@code Sable.HELPER}.
	 * </p>
	 *
	 * @param level the main level
	 * @param pos the position to check (may be null)
	 * @param baseShape the base voxel shape
	 * @return {@code baseShape} unchanged
	 */
	public static VoxelShape addSubLevelCollisionObstacles(Level level, BlockPos pos, VoxelShape baseShape) {
		if (!isSableLoaded() || level == null || pos == null) {
			return baseShape;
		}
		// TODO: Re-enable when Sable exposes proper collision API
		// Lib.LOG.debug("[SableCollisionCompat] addSubLevelCollisionObstacles: returning baseShape for pos={}", pos);
		return baseShape;
	}
}