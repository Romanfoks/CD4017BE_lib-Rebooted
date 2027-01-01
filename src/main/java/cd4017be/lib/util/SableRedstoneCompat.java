package cd4017be.lib.util;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import cd4017be.lib.Lib;

/** Redstone signal compatibility with {@code sable} sub-levels.
 * Uses reflection to avoid hard dependency on Sable. */
public final class SableRedstoneCompat {

	private SableRedstoneCompat() {}

	/** @return whether the Sable mod is currently loaded */
	public static boolean isSableLoaded() {
		boolean loaded = ModList.get().isLoaded("sable");
		Lib.LOG.debug("[SableRedstoneCompat] isSableLoaded={}", loaded);
		return loaded;
	}

	/**
	 * Gets redstone signal strength from Sable sub-levels at the given position.
	 * @param level the main level
	 * @param pos the position in main level coordinates (may be null)
	 * @param side the direction to check
	 * @return signal strength from sub-levels, or 0 if Sable not loaded
	 */
	public static int getSubLevelRedstoneSignal(Level level, BlockPos pos, Direction side) {
		long start = System.nanoTime();
		if (!isSableLoaded() || level == null || pos == null || side == null) {
			Lib.LOG.debug("[SableRedstoneCompat] getSubLevelRedstoneSignal: early exit loaded={} level={} pos={} side={} time={}ms", 
				isSableLoaded(), level != null, pos != null, side, (System.nanoTime() - start) / 1_000_000);
			return 0;
		}
		Lib.LOG.info("[SableRedstoneCompat] getSubLevelRedstoneSignal START pos={} side={}", pos, side);
		try {
			long cStart = System.nanoTime();
			Class<?> subLevelContainerClass = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
			Lib.LOG.debug("[SableRedstoneCompat] Class load SubLevelContainer took {}ms", (System.nanoTime() - cStart) / 1_000_000);
			
			// Try to get container via Sable.HELPER.getContainer or SubLevelContainer.getContainer
			long fStart = System.nanoTime();
			Class<?> sableClass = Class.forName("dev.ryanhcode.sable.Sable");
			Field helperField = sableClass.getField("HELPER");
			Object helper = helperField.get(null);
			Lib.LOG.debug("[SableRedstoneCompat] get HELPER field took {}ms helper={}", (System.nanoTime() - fStart) / 1_000_000, helper);
			
			Object container = null;
			if (helper != null) {
				// Try helper.getContainer(level)
				for (Method m : helper.getClass().getMethods()) {
					if (m.getName().equals("getContainer") && m.getParameterCount() == 1) {
						try {
							Object result = m.invoke(helper, level);
							if (result != null) {
								container = result;
								Lib.LOG.debug("[SableRedstoneCompat] helper.getContainer succeeded");
								break;
							}
						} catch (Exception e) {
							// ignore
						}
					}
				}
			}
			
			// Fallback: SubLevelContainer.getContainer(Level)
			if (container == null) {
				Lib.LOG.debug("[SableRedstoneCompat] trying SubLevelContainer.getContainer");
				Method getContainer = subLevelContainerClass.getMethod("getContainer", Level.class);
				container = getContainer.invoke(null, level);
			}
			Lib.LOG.info("[SableRedstoneCompat] getContainer invoke took {}ms container={}", (System.nanoTime() - fStart) / 1_000_000, container);
			if (container == null) {
				Lib.LOG.warn("[SableRedstoneCompat] getContainer returned null for level={}", level);
				return 0;
			}

			long mStart = System.nanoTime();
			Method getAllSubLevels = subLevelContainerClass.getMethod("getAllSubLevels");
			Lib.LOG.debug("[SableRedstoneCompat] getMethod getAllSubLevels took {}ms", (System.nanoTime() - mStart) / 1_000_000);
			
			long invStart = System.nanoTime();
			java.util.Collection<?> subLevels = (java.util.Collection<?>) getAllSubLevels.invoke(container);
			Lib.LOG.info("[SableRedstoneCompat] getAllSubLevels invoke took {}ms subLevels={}", (System.nanoTime() - invStart) / 1_000_000, subLevels != null ? subLevels.size() : "null");
			if (subLevels == null || subLevels.isEmpty()) {
				Lib.LOG.warn("[SableRedstoneCompat] No subLevels found for level={}", level);
				return 0;
			}

			int maxSignal = 0;
			Class<?> subLevelClass = Class.forName("dev.ryanhcode.sable.sublevel.SubLevel");
			Method getLevel = subLevelClass.getMethod("getLevel");

			int checked = 0;
			for (Object subLevel : subLevels) {
				long slStart = System.nanoTime();
				Object subLevelLevel = getLevel.invoke(subLevel);
				if (!(subLevelLevel instanceof Level)) continue;
				Level subWorld = (Level) subLevelLevel;
				int signal = subWorld.getSignal(pos, side);
				if (signal > maxSignal) maxSignal = signal;
				checked++;
				long slTime = System.nanoTime() - slStart;
				if (slTime > 10_000_000) Lib.LOG.warn("[SableRedstoneCompat] SubLevel signal check took {}ms pos={}", slTime / 1_000_000, pos);
			}
			Lib.LOG.info("[SableRedstoneCompat] getSubLevelRedstoneSignal END pos={} side={} maxSignal={} checked={}/{} totalTime={}ms", 
				pos, side, maxSignal, checked, subLevels.size(), (System.nanoTime() - start) / 1_000_000);
			return maxSignal;
		} catch (Throwable e) {
			Lib.LOG.error("[SableRedstoneCompat] getSubLevelRedstoneSignal ERROR pos={} side={} time={}ms", pos, side, (System.nanoTime() - start) / 1_000_000, e);
			return 0;
		}
	}
}