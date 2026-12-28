package cd4017be.api.grid;

import static net.minecraft.core.registries.BuiltInRegistries.ITEM;

import cd4017be.lib.network.INBTSynchronized;
import cd4017be.lib.network.Sync;
import cd4017be.lib.render.model.JitBakedModel;
import cd4017be.lib.util.ItemFluidUtil;
import cd4017be.math.Orient;
import it.unimi.dsi.fastutil.shorts.ShortArrays;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**Parent class for all microblock devices.
 * @author CD4017BE */
public abstract class GridPart implements IPortHolder, INBTSynchronized {

	public IGridHost host;
	/** filled & 1 << (x + 4*y + 16*z) */
	@Sync(to = Sync.ALL)
	public long bounds;
	/** x & 0x000f | y & 0x00f0 | z & 0x0f00 | type & 0xf000 */
	public short[] ports;

	@Sync(to = Sync.ALL, tag = "ports")
	public byte[] portsSync() {
		return cd4017be.lib.util.Utils.putShortArray(ports);
	}

	public void portsSync(byte[] data) {
		if (data != null && data.length > 0)
			ports = cd4017be.lib.util.Utils.getShortArray(data);
	}

	public GridPart(int ports) {
		this.ports = ports == 0 ? ShortArrays.EMPTY_ARRAY : new short[ports];
	}

	/**@return the {@link IGridItem} that creates this part. */
	public abstract Item item();

	/**@return the ItemStack dropped on removal. */
	public ItemStack asItemStack() {
		return new ItemStack(item());
	}

	/**Called server side when adding, removing, loading or unloading a part.
	 * @param host the new host when loaded/added or null when unloaded/removed
	 * @return usually this, but may be different part replacing it */
	public GridPart setHost(IGridHost host) {
		this.host = host;
		return this;
	}

	/**@param b new bounds (must not overlap with other parts) */
	public void setBounds(long b) {
		long old = bounds;
		bounds = b;
		host.updateBounds();
		for (int i = 0; i < 6; i++) {
			long f = FACES[i];
			if ((old & f) != 0 ^ (b & f) == 0) continue;
			Direction d = Direction.from3DDataValue(i^1);
			if (analogOutput(d) > 0)
				host.updateNeighbor(d.getOpposite());
		}
		host.onPartChange();
	}

	/**@return the layer occupied by the part:
	 * {@link #L_OUTER} parts can overlap with {@link #L_INNER} parts.
	 * {@link #L_OUTER} and {@link #L_FULL} are considered opaque. */
	public byte getLayer() {
		return L_FULL;
	}

	@Override
	public void storeState(CompoundTag nbt, int mode) {
		INBTSynchronized.super.storeState(nbt, mode);
		nbt.putString("id", item().builtInRegistryHolder().key().location().toString());
	}

	/**@param player
	 * @param hand used hand or null if left click
	 * @param hit original ray trace hit
	 * @param pos hit voxel pos
	 * @return action result */
	public InteractionResult onInteract(Player player, InteractionHand hand, BlockHitResult hit, int pos) {
		if (hand != null) return InteractionResult.PASS;
		if (!player.level().isClientSide && player.getMainHandItem().getItem() instanceof IGridItem) {
			IGridHost host = this.host;
			host.removePart(this);
			host.removeIfEmpty();
			if (!player.isCreative())
				ItemFluidUtil.dropStack(asItemStack(), player);
		}
		return InteractionResult.CONSUME;
	}

	/**@param model used to render the grid block
	 * @param opaque voxels for visibility testing */
	@OnlyIn(Dist.CLIENT)
	public abstract void fillModel(JitBakedModel model, long opaque);

	/**@param side the neighbor block is powered from
	 * @return redstone level emitted on touching outer faces */
	public int analogOutput(Direction side) {
		return 0;
	}

	/**when an adjacent block changes
	 * @param world
	 * @param pos changed block's postion
	 * @param dir side of this grid */
	public void onBlockChange(Level world, BlockPos pos, Direction dir) {}

	/**when an adjacent TileEntity changes
	 * @param world
	 * @param pos changed TE's postion
	 * @param dir side of this grid */
	public void onTEChange(Level world, BlockPos pos, Direction dir) {}

	/**When replicated or disassembled in a Microblock Workbench.
	 * Parts should clear their contents here to prevent resource duplication.
	 * @param world
	 * @param pos for dropping items and such
	 * @return whether data has changed */
	public boolean dissassemble(Level world, BlockPos pos) {return false;}

	/**When merging two grid blocks together
	 * @param other grid to merge in
	 * @return whether to add this part */
	public boolean merge(IGridHost other) {
		return true;
	}

	/**@return whether this part can rotate in the horizontal plane */
	public boolean canRotate() { return false; }

	/**@param steps rotation steps along north -> east -> south -> west */
	public void rotate(int steps) {
		long b = bounds, b1 = 0;
		int i, idx, idz;
		switch(steps & 3) {
		case 1: i = 3; idx = 16; idz = -65; break;
		case 2: i = 51; idx = -1; idz = -12; break;
		case 3: i = 48; idx = -16; idz = 65; break;
		default: return;
		}
		for (int z = 0; z < 4; z++, b >>>= 12, i += idz)
			for (int x = 0; x < 4; x++, b >>>= 1, i += idx)
				b1 |= (b & 0x1111) << i;
		bounds = b1;
	}

	/**@param b voxel mask
	 * @param steps rotation steps along north -> east -> south -> west
	 * @return bounds rotated around the center of their own bounding box */
	public static long rotateBounds(long b, int steps) {
		int x0 = 4, x1 = -1, z0 = 4, z1 = -1;
		for (int p = 0; p < 64; p++) if ((b & 1L << p) != 0) {
			int x = p & 3, z = p >> 4 & 3;
			if (x < x0) x0 = x;
			if (x > x1) x1 = x;
			if (z < z0) z0 = z;
			if (z > z1) z1 = z;
		}
		if (x1 < 0) return b;
		long b1 = 0;
		switch(steps & 3) {
		case 1:
			for (int p = 0; p < 64; p++) if ((b & 1L << p) != 0)
				b1 |= 1L << (x0 + z1 - (p >> 4 & 3) | p & 12 | (z0 + (p & 3) - x0) << 4);
			return b1;
		case 2:
			for (int p = 0; p < 64; p++) if ((b & 1L << p) != 0)
				b1 |= 1L << (x0 + x1 - (p & 3) | p & 12 | (z0 + z1 - (p >> 4 & 3)) << 4);
			return b1;
		case 3:
			for (int p = 0; p < 64; p++) if ((b & 1L << p) != 0)
				b1 |= 1L << (x0 + (p >> 4 & 3) - z0 | p & 12 | (z0 + x1 - (p & 3)) << 4);
			return b1;
		default: return b;
		}
	}

	/**@return {x0, x1, y0, y1, z0, z1} extents of the voxel mask, or null when empty */
	private static int[] boundsExtents(long b) {
		int x0 = 4, x1 = -1, y0 = 4, y1 = -1, z0 = 4, z1 = -1;
		for (int p = 0; p < 64; p++) if ((b & 1L << p) != 0) {
			int x = p & 3, y = p >> 2 & 3, z = p >> 4 & 3;
			if (x < x0) x0 = x; if (x > x1) x1 = x;
			if (y < y0) y0 = y; if (y > y1) y1 = y;
			if (z < z0) z0 = z; if (z > z1) z1 = z;
		}
		return x1 < 0 ? null : new int[] {x0, x1, y0, y1, z0, z1};
	}

	/**Shift a voxel mask by an integer offset inside the same grid block (no wrapping).
	 * @return shifted mask, or 0 if any voxel would leave the 4x4x4 grid */
	private static long translateBounds(long b, int dx, int dy, int dz) {
		if ((dx | dy | dz) == 0) return b;
		long out = 0;
		for (int p = 0; p < 64; p++) if ((b & 1L << p) != 0) {
			int x = (p & 3) + dx, y = (p >> 2 & 3) + dy, z = (p >> 4 & 3) + dz;
			if (x < 0 || y < 0 || z < 0 || x > 3 || y > 3 || z > 3) return 0;
			out |= 1L << (x | y << 2 | z << 4);
		}
		return out;
	}

	/**Shift port coordinates by an integer offset inside the same grid block (no wrapping). */
	public static void translatePorts(short[] ports, int dx, int dy, int dz) {
		if ((dx | dy | dz) == 0) return;
		int ox = dx << 1, oy = dy << 1, oz = dz << 1;
		for (int i = 0; i < ports.length; i++) {
			int p = ports[i];
			ports[i] = (short)((p & 0xf000)
				| ((p & 15) + ox & 15)
				| (((p >> 4 & 15) + oy & 15) << 4)
				| (((p >> 8 & 15) + oz & 15) << 8));
		}
	}

	/**Rotate a voxel mask around the center of the 4x4x4 grid block by a re-orientation.
	 * This is an exact bijection of the 64 voxel indices (no rounding or wrapping). */
	private static long rotateGrid(long b, int o) {
		int shX = o << 1 & 12, shY = o >> 3 & 12, shZ = o >> 7 & 12;
		int mir = o & 0x111;
		long b1 = 0;
		for (int p = 0; p < 64; p++) if ((b & 1L << p) != 0) {
			int x = p & 3, y = p >> 2 & 3, z = p >> 4 & 3;
			if ((mir & 1) != 0) x = 3 - x;
			if ((mir & 0x10) != 0) y = 3 - y;
			if ((mir & 0x100) != 0) z = 3 - z;
			b1 |= 1L << (x << (shX >> 1) | y << (shY >> 1) | z << (shZ >> 1));
		}
		return b1;
	}

	/**@return the re-orientation matching a rotation around the given face normal */
	protected static int rotOrientation(int steps, Direction axis) {
		int st = steps & 3, aid = axis.getAxis().ordinal();
		if (axis.getAxisDirection() == Direction.AxisDirection.NEGATIVE) st = 4 - st;
		return Orient.rot(aid, st);
	}

	/**@param b voxel mask
	 * @param steps rotation steps around the given face normal
	 * @param axis the clicked face normal
	 * @return bounds rotated around their own center, kept inside the 4x4x4 grid */
	public static long rotateBounds(long b, int steps, Direction axis) {
		if ((steps & 3) == 0 || b == 0) return b;
		int o = rotOrientation(steps, axis);
		int[] d = chooseRotationOffset(b, o, axis.getAxis().ordinal());
		return translateBounds(rotateGrid(b, o), d[0], d[1], d[2]);
	}

	/**@return sum of doubled voxel center coordinates (2x+1, 2y+1, 2z+1) */
	private static int[] boundsSum(long b) {
		int[] s = new int[3];
		for (int p = 0; p < 64; p++) if ((b & 1L << p) != 0) {
			s[0] += (p & 3) * 2 + 1;
			s[1] += (p >> 2 & 3) * 2 + 1;
			s[2] += (p >> 4 & 3) * 2 + 1;
		}
		return s;
	}

	/**@return whether repeatedly applying the same rotation and offset forms an
	 * exact 4-step cycle with every intermediate shape inside the 4x4x4 grid */
	private static boolean validOrbit(long old, int o, int[] t) {
		long b = old;
		for (int k = 0; k < 4; k++) {
			b = translateBounds(rotateGrid(b, o), t[0], t[1], t[2]);
			if (b == 0) return false;
		}
		return b == old;
	}

	/**Chosen rotation offset for consecutive 90° steps around the same face normal.
	 * Cached on the part so four clicks form a closed cycle around one fixed pivot
	 * near the part's own center instead of drifting on each click. */
	private transient int cachedRotO = -1;
	private transient int[] cachedRotT;

	private int[] rotationOffset(long old, int o, int aid) {
		int[] t = cachedRotO == o && cachedRotT != null && validOrbit(old, o, cachedRotT)
			? cachedRotT : chooseRotationOffset(old, o, aid);
		cachedRotO = o;
		cachedRotT = t;
		return t;
	}

	/**@param aid rotation axis index: X = 0, Y = 1, Z = 2 */
	private static int[] chooseRotationOffset(long old, int o, int aid) {
		int a1 = (aid + 1) % 3, a2 = (aid + 2) % 3;
		int[] s0 = boundsSum(old);
		int[] best = null;
		long bestSwing = Long.MAX_VALUE;
		int bestL1 = 99;
		for (int u = -4; u <= 4; u++) for (int v = -4; v <= 4; v++) {
			int l1 = Math.abs(u) + Math.abs(v);
			if (l1 > 4) continue;
			int[] t = new int[3];
			t[a1] = u; t[a2] = v;
			if (!validOrbit(old, o, t)) continue;
			int[] s1 = boundsSum(translateBounds(rotateGrid(old, o), t[0], t[1], t[2]));
			long swing = (long)(s1[0] - s0[0]) * (s1[0] - s0[0])
				+ (long)(s1[1] - s0[1]) * (s1[1] - s0[1])
				+ (long)(s1[2] - s0[2]) * (s1[2] - s0[2]);
			if (best == null || swing < bestSwing || (swing == bestSwing && l1 < bestL1)) {
				bestSwing = swing; bestL1 = l1; best = t;
			}
		}
		return best == null ? new int[] {0, 0, 0} : best;
	}

	/**@return the bounds this part would occupy after rotating around a clicked face normal */
	public long rotateBounds(int steps, Direction axis) {
		if ((steps & 3) == 0 || bounds == 0) return bounds;
		int o = rotOrientation(steps, axis);
		int[] t = rotationOffset(bounds, o, axis.getAxis().ordinal());
		return translateBounds(rotateGrid(bounds, o), t[0], t[1], t[2]);
	}

	/**Rotate this part around the normal axis of a clicked grid face,
	 * keeping the part near its own center and inside the 4x4x4 grid.
	 * Bounds, ports and part state all use the same re-orientation and translation.
	 * @param steps rotation steps (clockwise as seen along the normal)
	 * @param axis axis of the normal: X, Y or Z */
	public void rotateInPlace(int steps, Direction axis) {
		if ((steps & 3) == 0 || bounds == 0) return;
		int o = rotOrientation(steps, axis);
		int[] d = rotationOffset(bounds, o, axis.getAxis().ordinal());
		long grid = rotateGrid(bounds, o);
		bounds = translateBounds(grid, d[0], d[1], d[2]);
		if (ports.length > 0) {
			rotate(ports, o);
			translatePorts(ports, d[0], d[1], d[2]);
		}
		onAxisRotate(o, steps, axis, d[0], d[1], d[2]);
	}

	/**Hook for part-specific state rotation around the grid block center.
	 * @param dx,dy,dz the subsequent offset applied to bounds and ports */
	protected void onAxisRotate(int o, int steps, Direction axis, int dx, int dy, int dz) {
		onAxisRotate(o, steps, axis);
	}

	protected void onAxisRotate(int o, int steps, Direction axis) {}

	/**Rotate ports and position fields using a re-orientation. */
	public static void rotate(short[] ports, int o) {
		int sign = (o & 0x111) * 15;
		for (int i = 0; i < ports.length; i++) {
			int p = ports[i];
			p = (p ^ sign) - (sign & 0x777);
			ports[i] = (short)(p & 0xf000
				| (p & 15) << (o << 1 & 12)
				| (p >> 4 & 15) << (o >> 3 & 12)
				| (p >> 8 & 15) << (o >> 7 & 12)
			);
		}
	}

	/**Rotate this part around the center of its own bounds instead of the grid block center.
	 * @param steps rotation steps along north -> east -> south -> west */
	public void rotateInPlace(int steps) {
		if ((steps & 3) == 0) return;
		int x0 = 4, x1 = -1, z0 = 4, z1 = -1;
		for (int p = 0; p < 64; p++) if ((bounds & 1L << p) != 0) {
			int x = p & 3, z = p >> 4 & 3;
			if (x < x0) x0 = x;
			if (x > x1) x1 = x;
			if (z < z0) z0 = z;
			if (z > z1) z1 = z;
		}
		if (x1 < 0) return;
		rotate(steps);
		int dx, dz;
		switch(steps & 3) {
		case 1: dx = x0 + z1 - 3; dz = z0 - x0; break;
		case 2: dx = x0 + x1 - 3; dz = z0 + z1 - 3; break;
		default: dx = x0 - z0; dz = z0 + x1 - 3; break;
		}
		translate(dx, 0, dz);
	}

	/**Rotate only port directions, keeping voxel positions unchanged.
	 * Used for the "bend" mode: the part stays where it is, only its
	 * connection directions change. Default implementation rotates in place;
	 * parts like Cable override this to move only ports. */
	public void bend(int steps) {
		rotateInPlace(steps);
	}

	/**Translate the part within the same grid block (no wrapping).
	 * @param dx x offset in voxels
	 * @param dy y offset in voxels
	 * @param dz z offset in voxels */
	public void translate(int dx, int dy, int dz) {
		if ((dx | dy | dz) == 0) return;
		bounds = translateBounds(bounds, dx, dy, dz);
		translatePorts(ports, dx, dy, dz);
	}

	/**@param d direction
	 * @param n grid steps 1...3
	 * @return whether this part can be moved */
	public boolean canMove(Direction d, int n) {return false;}

	/**@param d direction
	 * @param n grid steps 1...3
	 * @return part moved to adjacent block: null = all in old block,
	 * this = all in next block, new = split over two blocks */
	public GridPart move(Direction d, int n) {
		int id = d.ordinal(), s = step(id);
		long b0 = bounds, b1 = b0 & mask(id, n); b0 &= ~b1;
		if ((id & 1) == 0) {
			b0 >>>= s * n;
			b1 <<= s * (4 - n);
		} else {
			b0 <<= s * n;
			b1 >>>= s * (4 - n);
		}
		if (b0 == 0) {
			bounds = b1;
			return this;
		}
		bounds = b0;
		if (b1 == 0) return null;
		return copy(b1);
	}

	protected GridPart copy(long bounds) {
		return null;
	}

	/**@param pos x & 0x03 | y & 0x0c | z & 0x30
	 * @param dir side of the cell
	 * @param type type & 7 | master & 8
	 * @return x & 0x000f | y & 0x00f0 | z & 0x0f00 | type & 0xf000 */
	public static short port(int pos, Direction dir, int type) {
		return (short)((pos << 1 & 6 | pos << 3 & 0x60 | pos << 5 & 0x600 | type << 12)
		+ 0x111 + (dir.getStepX() | dir.getStepY() << 4 | dir.getStepZ() << 8));
	}

	/**@param p0 first corner index
	 * @param p1 second corner index
	 * @return bounds with the given cuboid of voxels filled */
	public static long bounds(int p0, int p1) {
		long b = 1L << p0;
		if (p1 == p0) return b;
		int i = (p1 & 3) - (p0 & 3);
		for (;i > 0; i--) b |= b << 1;
		for (;i < 0; i++) b |= b >>> 1;
		i = (p1 & 12) - (p0 & 12) >> 2;
		for (;i > 0; i--) b |= b << 4;
		for (;i < 0; i++) b |= b >>> 4;
		i = (p1 & 48) - (p0 & 48) >> 4;
		for (;i > 0; i--) b |= b << 16;
		for (;i < 0; i++) b |= b >>> 16;
		return b;
	}

	/**@param b bounds to fill
	 * @param f initial fill
	 * @return connected region containing f */
	public static long floodFill(long b, long f) {
		f &= b;
		while(f != (f |= outline(f) & b));
		return f;
	}

	public static long outline(long b) {
		return
		  b << 1 & 0xeeee_eeee_eeee_eeeeL
		| b >> 1 & 0x7777_7777_7777_7777L
		| b << 4 & 0xfff0_fff0_fff0_fff0L
		| b >> 4 & 0x0fff_0fff_0fff_0fffL
		| b <<16 & 0xffff_ffff_ffff_0000L
		| b >>16 & 0x0000_ffff_ffff_ffffL;
	}

	/**@param dir BTNSWE index
	 * @return x->1, y->4, z->16 */
	public static int step(int dir) {
		return 0xb424 >>> dir * 3 & 0x15;
	}

	/**@param dir BTNSWE index
	 * @param n steps
	 * @return voxel mask */
	public static long mask(int dir, int n) {
		long m = FACES[dir];
		if (n == 1) return m;
		int s = step(dir);
		if ((dir & 1) != 0) m >>>= s * (n - 1);
		while(--n > 0) m |= m << s;
		return m;
	}

	public static float[] vec(int pos) {
		return new float[] {pos & 3, pos >> 2 & 3, pos >> 4 & 3};
	}

	public static void move(short[] ports, Direction d, int n, boolean newBlock) {
		if (ports.length == 0) return;
		int ofs = (
			  d.getStepX() * n + 4 << 1
			| d.getStepY() * n + 4 << 5
			| d.getStepZ() * n + 4 << 9
		) & 0x777;
		int m = (d.ordinal() & 1 ^ (newBlock ? 0 : 1))
			<< d.getAxis().ordinal() * 4 + 3;
		for (int i = 0; i < ports.length; i++)
			ports[i] = (short)(ports[i] + ofs ^ m);
	}

	/**@param part optional old part to reuse
	 * @param nbt data
	 * @param mode sync mode
	 * @return loaded part */
	public static GridPart load(GridPart part, CompoundTag nbt, int mode) {
		Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(nbt.getString("id")));
		if (part == null || part.item() != item)
			part = item instanceof IGridItem ? ((IGridItem)item).createPart() : null;
		if (part != null) part.loadState(nbt, mode);
		return part;
	}

	public static BlockState GRID_HOST_BLOCK;

	/** layers */
	public static final byte L_OUTER = 1, L_INNER = -1, L_FULL = 0;

	public static final long[] FACES = {
		0x000f_000f_000f_000fL,
		0xf000_f000_f000_f000L,
		0x0000_0000_0000_ffffL,
		0xffff_0000_0000_0000L,
		0x1111_1111_1111_1111L,
		0x8888_8888_8888_8888L
	};

}