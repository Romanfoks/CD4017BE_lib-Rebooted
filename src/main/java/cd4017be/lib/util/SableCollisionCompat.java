package cd4017be.lib.util;

import java.lang.reflect.Method;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.fml.ModList;

/** Collision compatibility with {@code sable} sub-levels.
 * Uses reflection to avoid hard dependency on Sable Companion. */
public final class SableCollisionCompat {

    private SableCollisionCompat() {}

    /** @return whether the Sable mod is currently loaded */
    public static boolean isSableLoaded() {
        return ModList.get().isLoaded("sable");
    }

    /**
     * Add Sable sub-level bounding boxes as additional collision obstacles for the given position.
     * <p>
     * When Sable is loaded, the returned shape will include the bounding boxes of all
     * intersecting sub-levels as an {@code OR} union with the base shape.
     * </p>
     *
     * @param level      the level to search
     * @param pos        the global block position to check around
     * @param baseShape  the base collision shape (e.g. from Grid or BlockTE)
     * @return a shape that includes Sable sub-level bounding boxes, or baseShape if Sable is not loaded
     */
    public static VoxelShape addSubLevelCollisionObstacles(Level level, BlockPos pos, VoxelShape baseShape) {
        if (!isSableLoaded() || level == null) return baseShape;

        try {
            // Try to access Sable's API via reflection
            Class<?> sableHelperClass = Class.forName("com.sablemod.Sable");
            Method getHelper = sableHelperClass.getMethod("getHelper");
            Object helper = getHelper.invoke(null);
            
            // Create bounding box for the block position
            Class<?> boundingBoxClass = Class.forName("com.sablemod.util.BoundingBox3d");
            Object bbox = boundingBoxClass.getConstructor(double.class, double.class, double.class, double.class, double.class, double.class)
                .newInstance(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
            
            Method getIntersecting = helper.getClass().getMethod("getAllIntersecting", Class.forName("net.minecraft.world.level.Level"), boundingBoxClass);
            Iterable<?> intersecting = (Iterable<?>) getIntersecting.invoke(helper, level, bbox);
            
            VoxelShape result = baseShape;
            for (Object subLevel : intersecting) {
                Method getBoundingBox = subLevel.getClass().getMethod("boundingBox");
                Object subBBox = getBoundingBox.invoke(subLevel);
                
                Method getMinX = subBBox.getClass().getMethod("minX");
                Method getMinY = subBBox.getClass().getMethod("minY");
                Method getMinZ = subBBox.getClass().getMethod("minZ");
                Method getMaxX = subBBox.getClass().getMethod("maxX");
                Method getMaxY = subBBox.getClass().getMethod("maxY");
                Method getMaxZ = subBBox.getClass().getMethod("maxZ");
                
                double minX = (double) getMinX.invoke(subBBox);
                double minY = (double) getMinY.invoke(subBBox);
                double minZ = (double) getMinZ.invoke(subBBox);
                double maxX = (double) getMaxX.invoke(subBBox);
                double maxY = (double) getMaxY.invoke(subBBox);
                double maxZ = (double) getMaxZ.invoke(subBBox);
                
                VoxelShape subShape = Shapes.box(minX, minY, minZ, maxX, maxY, maxZ);
                result = Shapes.or(result, subShape);
            }
            return result;
        } catch (ReflectiveOperationException e) {
            // Sable API changed or not available - fall back to base shape
            return baseShape;
        } catch (Exception e) {
            // Any other error - fall back to base shape
            return baseShape;
        }
    }
}
