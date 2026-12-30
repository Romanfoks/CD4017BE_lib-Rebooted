package cd4017be.lib.util;

import java.lang.reflect.Method;
import java.lang.reflect.Constructor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Redstone signal compatibility with {@code sable} sub-levels.
 * Uses reflection to avoid hard dependency on Sable Companion. */
public final class SableRedstoneCompat {

    private SableRedstoneCompat() {}

    /** @return whether the Sable mod is currently loaded */
    public static boolean isSableLoaded() {
        return ModList.get().isLoaded("sable");
    }

    /**
     * Gets redstone signal from adjacent sub-levels (if in main world) or parent level (if in sub-level).
     * @param level the level to check
     * @param pos the position to check from
     * @param side the direction to check
     * @return redstone signal strength, or 0 if none
     */
    public static int getSubLevelRedstoneSignal(Level level, Object pos, Direction side) {
        if (!isSableLoaded() || level == null || side == null) return 0;
        
        try {
            // Check if we're in a sub-level (EmbeddedPlotLevelAccessor)
            Class<?> embeddedPlotAccessorClass = Class.forName("dev.ryanhcode.sable.sublevel.plot.EmbeddedPlotLevelAccessor");
            if (embeddedPlotAccessorClass.isInstance(level)) {
                // We're in a sub-level, check parent level
                Method getLevel = level.getClass().getMethod("getLevel");
                Level parentLevel = (Level) getLevel.invoke(level);
                if (parentLevel != null) {
                    Method relative = pos.getClass().getMethod("relative", Direction.class);
                    Object pos1 = relative.invoke(pos, side);
                    Method getBlockState = level.getClass().getMethod("getBlockState", pos.getClass());
                    Object state1 = getBlockState.invoke(level, pos1);
                    Class<?> blockClass = state1.getClass().getMethod("getBlock").invoke(state1).getClass();
                    if (isITERedstone(blockClass)) {
                        Method redstoneSignal = blockClass.getMethod("redstoneSignal", Direction.class, boolean.class);
                        Object sideOpposite = side.getClass().getMethod("getOpposite").invoke(side);
                        return (int) redstoneSignal.invoke(blockClass.getMethod("getBlock").invoke(state1), sideOpposite, false);
                    }
                }
                return 0;
            } else {
                // We're in main world, check all sub-levels
                Class<?> subLevelContainerClass = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
                Method getContainer = subLevelContainerClass.getMethod("getContainer", Level.class);
                Object container = getContainer.invoke(null, level);
                if (container != null) {
                    Method getAllSubLevels = container.getClass().getMethod("getAllSubLevels");
                    Iterable<?> subLevels = (Iterable<?>) getAllSubLevels.invoke(container);
                    
                    for (Object subLevel : subLevels) {
                        Method getLevel = subLevel.getClass().getMethod("getLevel");
                        Level subLevelLevel = (Level) getLevel.invoke(subLevel);
                        Object pos1 = pos.getClass().getMethod("relative", Direction.class).invoke(pos, side);
                        Method getBlockState = subLevelLevel.getClass().getMethod("getBlockState", pos.getClass());
                        Object state1 = getBlockState.invoke(subLevelLevel, pos1);
                        Class<?> blockClass = state1.getClass().getMethod("getBlock").invoke(state1).getClass();
                        if (isITERedstone(blockClass)) {
                            Method redstoneSignal = blockClass.getMethod("redstoneSignal", Direction.class, boolean.class);
                            Object sideOpposite = side.getClass().getMethod("getOpposite").invoke(side);
                            return (int) redstoneSignal.invoke(blockClass.getMethod("getBlock").invoke(state1), sideOpposite, false);
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            // Sable API changed or not available - fall back to base signal
            return 0;
        } catch (Exception e) {
            // Any other error - fall back to base signal
            return 0;
        }
        return 0;
    }
    
    private static boolean isITERedstone(Class<?> blockClass) {
        try {
            Class<?> iteredstoneClass = Class.forName("net.minecraft.world.level.block.entity.ITERedstone");
            return iteredstoneClass.isAssignableFrom(blockClass);
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}
