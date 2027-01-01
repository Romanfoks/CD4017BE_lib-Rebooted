package cd4017be.lib.util;

import java.lang.reflect.Method;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.fml.ModList;

import cd4017be.lib.Lib;

/** Collision compatibility with {@code sable} sub-levels.
 * Uses reflection to avoid hard dependency on Sable Companion. */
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
	 * When Sable is loaded, the returned shape will include the bounding boxes of all
	 * sub-levels that occupy the same space as the given position.
	 *
	 * @param level the main level
	 * @param pos the position to check
	 * @param baseShape the base voxel shape
	 * @return a shape that includes Sable sub-level bounding boxes, or baseShape if Sable is not loaded
	 */
	public static VoxelShape addSubLevelCollisionObstacles(Level level, BlockPos pos, VoxelShape baseShape) {
		long start = System.nanoTime();
		if (!isSableLoaded() || level == null) {
			Lib.LOG.debug("[SableCollisionCompat] addSubLevelCollisionObstacles: early exit loaded={} level={} time={}ms", 
				isSableLoaded(), level != null, (System.nanoTime() - start) / 1_000_000);
			return baseShape;
		}
		Lib.LOG.info("[SableCollisionCompat] addSubLevelCollisionObstacles START pos={}", pos);
		try {
			// Try new Sable 2.0.7+ API first: Sable.HELPER.getContaining(level, pos)
			long cStart = System.nanoTime();
			Class<?> sableHelperClass = Class.forName("dev.ryanhcode.sable.Sable");
			Lib.LOG.debug("[SableCollisionCompat] Class load Sable took {}ms", (System.nanoTime() - cStart) / 1_000_000);
			
			// Try new API: static HELPER field with getContaining method
			long fStart = System.nanoTime();
			java.lang.reflect.Field helperField = sableHelperClass.getField("HELPER");
			Object helper = helperField.get(null);
			Lib.LOG.debug("[SableCollisionCompat] get HELPER field took {}ms helper={}", (System.nanoTime() - fStart) / 1_000_000, helper);
			
			if (helper == null) {
				Lib.LOG.warn("[SableCollisionCompat] Sable.HELPER is null");
				return baseShape;
			}

			// Try new API: getContaining(Level, BlockPos) - find method with correct signature
			long mStart = System.nanoTime();
			Method getContaining = null;
			for (Method m : helper.getClass().getMethods()) {
				if (m.getName().equals("getContaining") && m.getParameterCount() == 2) {
					Class<?>[] params = m.getParameterTypes();
					if (params[0].equals(Level.class) && params[1].equals(BlockPos.class)) {
						getContaining = m;
						break;
					}
				}
			}
			Lib.LOG.debug("[SableCollisionCompat] find getContaining took {}ms method={}", (System.nanoTime() - mStart) / 1_000_000, getContaining);
			
			if (getContaining == null) {
				Lib.LOG.warn("[SableCollisionCompat] getContaining(Level, BlockPos) not found on helper");
				return baseShape;
			}

			long invStart = System.nanoTime();
			Object subLevel = getContaining.invoke(helper, level, pos);
			Lib.LOG.info("[SableCollisionCompat] getContaining invoke took {}ms subLevel={}", (System.nanoTime() - invStart) / 1_000_000, subLevel);
			if (subLevel == null) {
				Lib.LOG.warn("[SableCollisionCompat] getContaining returned null for pos={}", pos);
				return baseShape;
			}

			// Get bounding box from subLevel
			long cStart2 = System.nanoTime();
			Class<?> boundingBoxClass = Class.forName("dev.ryanhcode.sable.util.BoundingBox3d");
			Lib.LOG.debug("[SableCollisionCompat] Class load BoundingBox3d took {}ms", (System.nanoTime() - cStart2) / 1_000_000);
			
			long mStart2 = System.nanoTime();
			Method getBoundingBox = subLevel.getClass().getMethod("getBoundingBox");
			Lib.LOG.debug("[SableCollisionCompat] getMethod getBoundingBox took {}ms", (System.nanoTime() - mStart2) / 1_000_000);
			
			long invStart2 = System.nanoTime();
			Object boundingBox = getBoundingBox.invoke(subLevel);
			Lib.LOG.info("[SableCollisionCompat] getBoundingBox invoke took {}ms boundingBox={}", (System.nanoTime() - invStart2) / 1_000_000, boundingBox);
			if (boundingBox == null) {
				Lib.LOG.warn("[SableCollisionCompat] getBoundingBox returned null for subLevel={}", subLevel);
				return baseShape;
			}

			long mStart3 = System.nanoTime();
			Method min = boundingBoxClass.getMethod("min");
			Method max = boundingBoxClass.getMethod("max");
			Lib.LOG.debug("[SableCollisionCompat] getMethod min/max took {}ms", (System.nanoTime() - mStart3) / 1_000_000);
			
			long invStart3 = System.nanoTime();
			Vec3 minVec = (Vec3) min.invoke(boundingBox);
			Vec3 maxVec = (Vec3) max.invoke(boundingBox);
			Lib.LOG.info("[SableCollisionCompat] min/max invoke took {}ms min={} max={}", (System.nanoTime() - invStart3) / 1_000_000, minVec, maxVec);

			VoxelShape subShape = net.minecraft.world.phys.shapes.Shapes.create(
				new net.minecraft.world.phys.AABB(minVec.x, minVec.y, minVec.z, maxVec.x, maxVec.y, maxVec.z)
			);
			VoxelShape result = net.minecraft.world.phys.shapes.Shapes.or(baseShape, subShape);
			long total = System.nanoTime() - start;
			Lib.LOG.info("[SableCollisionCompat] addSubLevelCollisionObstacles END pos={} totalTime={}ms", pos, total / 1_000_000);
			return result;
		} catch (Throwable e) {
			Lib.LOG.warn("[SableCollisionCompat] addSubLevelCollisionObstacles FAILED pos={} time={}ms - returning baseShape", pos, (System.nanoTime() - start) / 1_000_000, e);
			return baseShape;
        }
	}
}