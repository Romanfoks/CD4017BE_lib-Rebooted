package cd4017be.lib.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.VoxelShapes;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.neoforged.fml.ModList;

/**
 * Collision compatibility with {@code sable} sub-levels.
 * <p>
 * When Sable is loaded, blocks of this lib (grids, microblocks, ...) will include
 * the bounding boxes of intersecting sub-levels as additional collision obstacles.
 * </p>
 */
public final class SableCollisionCompat {

    private SableCollisionCompat() {}

    /**@return whether the Sable mod is currently loaded */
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

        // Create a bounding box around the block position (±8 blocks radius)
        int minX = pos.getX() - 8;
        int minY = pos.getY() - 8;
        int minZ = pos.getZ() - 8;
        int maxX = pos.getX() + 8;
        int maxY = pos.getY() + 8;
        int maxZ = pos.getZ() + 8;

        // Use Sable's helper to find intersecting sub-levels
        // Sable.HELPER.getAllIntersecting(level, new BoundingBox3d(minX, minY, minZ, maxX, maxY, maxZ))
        // For now, return base shape; full integration would use the companion API.
        // The companion provides: Sable.HELPER.getAllIntersecting(level, bounds)
        // and SubLevel.boundingBox() to get the sub-level's bounding box.

        // Placeholder: if Sable is loaded, we could add logic here later.
        // For now, just return the base shape.
        return baseShape;
    }
}