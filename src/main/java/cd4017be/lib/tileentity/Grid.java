package cd4017be.lib.tileentity;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import net.minecraft.world.level.block.state.BlockState;
import static cd4017be.lib.Content.GRID;
import static cd4017be.lib.Content.GRID1;
import static cd4017be.lib.network.Sync.*;
import static cd4017be.lib.tick.GateUpdater.GATE_UPDATER;
import static cd4017be.lib.tick.GateUpdater.TICK;
import static java.lang.Math.max;

import java.io.*;
import java.util.ArrayList;
import java.util.function.Predicate;

import cd4017be.api.grid.*;
import cd4017be.lib.Content;
import cd4017be.lib.block.BlockTE;
import cd4017be.lib.block.BlockTE.*;
import cd4017be.lib.render.model.JitBakedModel;
import cd4017be.lib.render.model.TileEntityModel;
import cd4017be.lib.tick.IGate;
import cd4017be.lib.util.HashOutputStream;

import cd4017be.lib.util.Utils;
import cd4017be.lib.util.VoxelShape4x4x4;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.minecraft.nbt.Tag;

/**@author CD4017BE */
public class Grid extends SyncTileEntity
implements IGridHost, ITEInteract, ITEShape, ITERedstone,
ITEBlockUpdate, ITEPickItem, IGate {

	private static final Logger LOG = LogManager.getLogger("cd4017be_lib.Grid");

	private final ExtGridPorts extPorts = new ExtGridPorts(this);
	private final ArrayList<GridPart> parts = new ArrayList<>();
	public long opaque, inner;
	public IDynamicPart[] dynamicParts;
	private int tLoad;
	private boolean occlude, updateOccl;

	public Grid(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public VoxelShape getShape(CollisionContext context) {
		if (level == null || worldPosition == null) return Shapes.empty();
		return new VoxelShape4x4x4(bounds()).shape();
	}

	@Override
	public InteractionResult onActivated(
		Player player, InteractionHand hand, BlockHitResult hit
	) {
		return onInteract(player, hand, hit);
	}

	@Override
	public void onClicked(Player player) {
		if (level == null || worldPosition == null) return;
		Vec3 from = player.getEyePosition(0);
		Vec3 to = from.add(player.getViewVector(0).scale(5));
		BlockHitResult hit = getShape(null).clip(from, to, worldPosition);
		if (hit != null) onInteract(player, null, hit);
	}

	@Override
	public void updateBounds() {
		long i = 0, o = 0;
		for (GridPart part : parts) {
			byte l = part.getLayer();
			if (l >= 0) o |= part.bounds;
			if (l <= 0) i |= part.bounds;
		}
		inner = i;
		if (opaque != (opaque = o) && !updateOccl) {
			updateOccl = true;
			if (level != null && !level.isClientSide)
				GATE_UPDATER.add(this);
		}
	}

	@Override
	public GridPart findPart(Predicate<GridPart> filter) {
		for (GridPart part : parts)
			if (filter.test(part))
				return part;
		return null;
	}

	@Override
	public void removePart(GridPart part) {
		if (!parts.remove(part) || unloaded) return;
		updateBounds();
		for (int i = 0; i < part.ports.length; i++) {
			short con = part.ports[i];
			if (extPorts.remove(con)) continue;
			if (part.isMaster(i)) part.setHandler(i, null);
			else {
				Port port = findPort(part, con);
				if (port != null) port.setHandler(null);
			}
		}
		updateRedstone(part);
		part.setHost(null);
		clientDirty(true);
	}

	@Override
	public void removeIfEmpty() {
		if (parts.isEmpty()) level.removeBlock(this.worldPosition, false);
	}

	@Override
	public boolean addPart(GridPart part) {
		if (part.host == this) return true;
		byte l = part.getLayer();
		if ((((l >= 0 ? opaque : 0) | (l <= 0 ? inner : 0)) & part.bounds) != 0) return false;
		if (l >= 0) opaque |= part.bounds;
		if (l <= 0) inner |= part.bounds;
		parts.add(part = part.setHost(this));
		connectPart(part);
		updateRedstone(part);
		clientDirty(true);
		return true;
	}

	private void connectPart(GridPart part) {
		if (extPorts.createWire(part, !unloaded)) return;
		for (int i = 0; i < part.ports.length; i++) {
			short con = part.ports[i];
			boolean master = part.isMaster(i);
			if (extPorts.createPort(con, master, !unloaded)) continue;
			Port port = findPort(part, con);
			if (port == null) continue;
			if (master) part.setHandler(i, port.getHandler());
			else port.setHandler(part.getHandler(i));
		}
	}

	private void updateRedstone(GridPart part) {
		for (int i = 0; i < 6; i++)
			if ((part.bounds & GridPart.FACES[i]) != 0) {
				Direction d = Direction.from3DDataValue(i);
				if (part.analogOutput(d.getOpposite()) > 0)
					updateNeighbor(d);
			}
	}

	@Override
	public void onPartChange() {
		clientDirty(true);
	}

	@Override
	public void storeState(CompoundTag nbt, int mode) {
		long start = System.nanoTime();
		LOG.info("[Grid:{}] storeState START mode={} parts={} pos={}", this.getBlockPos(), mode, parts.size(), this.worldPosition);
		super.storeState(nbt, mode);
		ListTag list = new ListTag();
		int partCount = 0;
		for (GridPart part : parts) {
			CompoundTag tag = new CompoundTag();
			long pStart = System.nanoTime();
			part.storeState(tag, mode);
			long pTime = System.nanoTime() - pStart;
			if (pTime > 5_000_000) LOG.warn("[Grid:{}] Part {} storeState took {}ms", this.worldPosition, part.getClass().getSimpleName(), pTime / 1_000_000);
			list.add(tag);
			partCount++;
		}
		nbt.put("parts", list);
		if ((mode & SAVE) != 0) {
			long extStart = System.nanoTime();
			nbt.put("extIO", extPorts.serializeNBT(net.minecraft.core.RegistryAccess.EMPTY));
			long extTime = System.nanoTime() - extStart;
			if (extTime > 5_000_000) LOG.warn("[Grid:{}] extIO serialize took {}ms", this.worldPosition, extTime / 1_000_000);
		}
		long total = System.nanoTime() - start;
		LOG.info("[Grid:{}] storeState END totalTime={}ms parts={} mode={}", this.worldPosition, total / 1_000_000, partCount, mode);
	}

	@Override
	public void loadState(CompoundTag nbt, int mode) {
		long start = System.nanoTime();
		LOG.info("[Grid:{}] loadState START mode={} pos={}", this.getBlockPos(), mode, this.worldPosition);
		super.loadState(nbt, mode);
		ListTag list = nbt.getList("parts", Tag.TAG_COMPOUND);
		LOG.info("[Grid:{}] loadState: NBT parts={} currentParts={}", this.worldPosition, list.size(), parts.size());
		boolean empty = (mode & SAVE) != 0 || list.size() != parts.size();
		if (empty) {
			LOG.info("[Grid:{}] loadState: clearing {} parts (empty={})", this.worldPosition, parts.size(), empty);
			parts.clear();
		}
		boolean mod = empty;
		int loaded = 0, skipped = 0;
		for (int i = 0; i < list.size(); i++) {
			GridPart part = empty ? null : parts.get(i);
			CompoundTag tag = list.getCompound(i);
			String partClass = tag.getString("class");
			long pStart = System.nanoTime();
			part = GridPart.load(part, tag, mode);
			long pTime = System.nanoTime() - pStart;
			if (part == null) {
				skipped++;
				LOG.warn("[Grid:{}] loadState: part {} index {} returned null (took {}ms)", this.worldPosition, partClass, i, pTime / 1_000_000);
				continue;
			}
			loaded++;
			if (pTime > 5_000_000) LOG.warn("[Grid:{}] Part {} load took {}ms", this.worldPosition, part.getClass().getSimpleName(), pTime / 1_000_000);
			if (empty) parts.add(part);
			else mod |= parts.set(i, part) != part;
		}
		updateBounds();
		if ((mode & SAVE) != 0) {
			if (nbt.contains("extIO", Tag.TAG_LONG_ARRAY)) {
				long extStart = System.nanoTime();
				extPorts.deserializeNBT(net.minecraft.core.RegistryAccess.EMPTY, (LongArrayTag)nbt.get("extIO"));
				long extTime = System.nanoTime() - extStart;
				if (extTime > 5_000_000) LOG.warn("[Grid:{}] extIO deserialize took {}ms", this.worldPosition, extTime / 1_000_000);
			}
			//state loaded from item after placement:
			if (!unloaded) onLoad();
			else tLoad = TICK;
		}
		// Always set host for parts on both sides so client parts can access host.pos() etc.
		parts.replaceAll(part -> part.setHost(this));
		// always index dynamic parts so GridTER.render() can call onVisible() and keep clients in sync
		updateTerParts();
		long total = System.nanoTime() - start;
		LOG.info("[Grid:{}] loadState END totalTime={}ms loaded={} skipped={} bounds={}", this.worldPosition, total / 1_000_000, loaded, skipped, bounds());
	}

	@Override
	public void onLoad() {
		if (level == null || worldPosition == null) {
			LOG.warn("[Grid] onLoad: level or worldPosition is null, skipping");
			return;
		}
		long start = System.nanoTime();
		LOG.info("[Grid:{}] onLoad START side={} parts={}", this.getBlockPos(), level.isClientSide ? "client" : "server", parts.size());
		// set host for parts on both sides so client parts can access host.pos() etc.
		parts.replaceAll(part -> part.setHost(this));
		if (!level.isClientSide) {
			parts.forEach(this::connectPart);
			extPorts.onLoad();
			clientDirty(true);
		} else {
			// on client, parts are loaded from chunk NBT; index dynamic parts for sync reads
			updateTerParts();
		}
		super.onLoad();
		refreshRender();
		long total = System.nanoTime() - start;
		LOG.info("[Grid:{}] onLoad END totalTime={}ms", this.worldPosition, total / 1_000_000);
	}

	@Override
	protected void onUnload() {
		super.onUnload();
		if (level == null || worldPosition == null) return;
		if (level.isClientSide) return;
		for (GridPart part : parts) part.setHost(null);
		extPorts.onUnload();
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (level == null || worldPosition == null) return;
		extPorts.onRemove();
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public ModelData getModelData() {
		if (level == null || worldPosition == null) return ModelData.EMPTY;
		JitBakedModel model = JitBakedModel.make(TileEntityModel.MODEL_DATA_BUILDER.build());
		long o = opaque;
		boolean open = (WALLS & ~o) != 0;
		if (!open) o |= ~BOUNDARY;
		for (GridPart part : parts)
			if (open || (part.bounds & BOUNDARY) != 0)
				part.fillModel(model, o);
		return model.finish();
	}

	private static final long BOUNDARY = 0xffff_f99f_f99f_ffffL;
	public static final long WALLS = 0x0660_6996_6996_0660L;

	@Override
	public int redstoneSignal(Direction side, boolean strong) {
		if (strong || side == null) return 0;
		int i = 0;
		long b = GridPart.FACES[side.ordinal()^1];
		for (GridPart part : parts)
			if ((part.bounds & b) != 0)
				i = max(i, part.analogOutput(side));
		return i;
	}

	@Override
	public void onNeighborBlockChange(BlockPos from, Block block, boolean moving) {
		if (level == null || worldPosition == null) return;
		Direction dir = Utils.getSide(from, worldPosition);
		if (dir == null) return;
		long b = GridPart.FACES[dir.ordinal()];
		for (GridPart part : parts)
			if ((part.bounds & b) != 0)
				part.onBlockChange(level, from, dir);
	}

	@Override
	public void updateNeighbor(Direction d) {
		if (unloaded || TICK == tLoad) return;
		if (level == null || worldPosition == null) return;
		BlockPos pos1 = worldPosition.relative(d);
		getBlockState(pos1, true).handleNeighborChanged(
			level, pos1, getBlockState().getBlock(), worldPosition, false
		);
	}

	@Override
	public Port findPort(GridPart except, short port) {
		long m = 0;
		boolean noWire = except == null;
		int port1 = port - 0x111;
		if ((port & 0x888) != 0) noWire = false;
		else m |= 1L << (port >> 1 & 3 | port >> 3 & 12 | port >> 5 & 48);
		if ((port1 & 0x888) != 0) noWire = false;
		else m |= 1L << (port1 >> 1 & 3 | port1 >> 3 & 12 | port1 >> 5 & 48);
		for (GridPart part : parts) {
			if ((part.bounds & m) == 0 || part == except) continue;
			if (noWire && part instanceof IWire) continue;
			int l = part.ports.length;
			for (int i = 0; i < l; i++)
				if (part.ports[i] == port)
					return new Port(part, i);
			if (l > 0) break;
		}
		return null;
	}

	@Override
	public Level world() {
		return level;
	}

	@Override
	public BlockPos pos() {
		return worldPosition;
	}

	@Override
	public ExtGridPorts extPorts() {
		return extPorts;
	}

	@Override
	public ItemStack getItem() {
		if (parts.isEmpty()) return ItemStack.EMPTY;
		ItemStack stack = new ItemStack(Content.grid);
		CompoundTag nbt = new CompoundTag();
		storeState(nbt, SAVE);
		nbt.remove("extIO");
		nbt.putString("id", net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE
			.getKey(Content.GRID.tileType).toString());
		stack.set(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA,
			net.minecraft.world.item.component.CustomData.of(nbt));
		return stack;
	}

	@Override
	public long bounds() {
		return opaque | inner;
	}

	/**Merge the other grid into this. Both TEs are usually unloaded when called.
	 * @param other
	 * @return can & did merge */
	public boolean merge(Grid other) {
		if ((inner & other.inner | opaque & other.opaque) != 0) return false;
		for (GridPart part : other.parts)
			if (part.merge(this)) parts.add(part);
		updateBounds();
		return true;
	}

	public boolean rotate(int steps) {
		for (GridPart part : parts)
			if (!part.canRotate()) return false;
		for (GridPart part : parts)
			part.rotate(steps);
		updateBounds();
		return true;
	}

	/**Rotate a single part in this loaded grid, keeping port connections and
	 * client state in sync. Used by tools that target one microblock/part.
	 * @param part part contained in this grid
	 * @param steps rotation steps north -> east -> south -> west
	 * @return whether the rotation succeeded */
	public boolean rotatePart(GridPart part, int steps) {
		return rotatePart(part, steps, Direction.UP);
	}

	public boolean rotatePart(GridPart part, int steps, Direction axis) {
		if (!parts.contains(part) || !part.canRotate() || (steps & 3) == 0) return false;
		long oldBounds = part.bounds;
		long b1 = part.rotateBounds(steps, axis);
		byte l = part.getLayer();
		long occupied = (l >= 0 ? opaque : 0) | (l <= 0 ? inner : 0);
		boolean blocked = ((occupied & ~oldBounds) & b1) != 0;
		if (b1 == 0 || blocked) return false;
		//disconnect old port connections before changing the part's ports
		for (int j = 0; j < part.ports.length; j++) {
			short con = part.ports[j];
			if (extPorts.remove(con)) continue;
			if (part.isMaster(j)) part.setHandler(j, null);
			else {
				Port port = findPort(part, con);
				if (port != null) port.setHandler(null);
			}
		}
		part.rotateInPlace(steps, axis);
		updateBounds();
		connectPart(part);
		updateRedstone(part);
		onPartChange();
		updateDisplay();
		return true;
	}

	/**Rotate a single part in place around its own center (horizontal only),
	 * without moving its voxels. Only port directions change, so connected
	 * neighbours are not affected. Used for the "bend" mode (sprinting). */
	public boolean rotatePartInPlace(GridPart part, int steps) {
		if (!parts.contains(part) || !part.canRotate() || (steps & 3) == 0) return false;
		//disconnect old port connections before changing the part's ports
		for (int j = 0; j < part.ports.length; j++) {
			short con = part.ports[j];
			if (extPorts.remove(con)) continue;
			if (part.isMaster(j)) part.setHandler(j, null);
			else {
				Port port = findPort(part, con);
				if (port != null) port.setHandler(null);
			}
		}
		part.bend(steps);
		updateBounds();
		connectPart(part);
		updateRedstone(part);
		onPartChange();
		updateDisplay();
		return true;
	}

	public boolean shift(Direction d, int n, Grid other) {
		if (other == null && (bounds() & GridPart.mask(d.ordinal(), n)) != 0)
			return false;
		for (GridPart part : parts)
			if (!part.canMove(d, n)) return false;
		for (int i = parts.size() - 1; i >= 0; i--) {
			GridPart part = parts.get(i);
			GridPart part1 = part.move(d, n);
			if (part1 == part) parts.remove(i);
			if (part1 != null && part1.merge(other))
				other.parts.add(part1);
		}
		return true;
	}

	private void updateTerParts() {
		int n = 0;
		long m = 0;
		for (int l = Math.min(parts.size(), 64), i = 0; i < l; i++)
			if (parts.get(i) instanceof IDynamicPart) {
				m |= 1L << i;
				n++;
			}
		IDynamicPart[] arr = n == 0 ? null
			: dynamicParts != null && dynamicParts.length == n ? dynamicParts
			: new IDynamicPart[n];
		for (int j = 0, i = 0; i < n; i++, j++) {
			while(m << ~j >= 0) j++;
			arr[i] = (IDynamicPart)parts.get(j);
		}
		dynamicParts = arr;
		update = false;
	}

	@Override
	protected byte writeSync(FriendlyByteBuf pkt, boolean init) {
		byte i = 0;
		for (GridPart part : parts)
			if (part instanceof IDynamicPart) {
				((IDynamicPart)part).writeSync(pkt, init);
				i++;
			}
		return i;
	}

	@Override
	protected void readSync(FriendlyByteBuf pkt, byte n) {
		if (dynamicParts == null) updateTerParts();
		if (dynamicParts != null && dynamicParts.length == n)
			for (IDynamicPart m : dynamicParts)
				m.readSync(pkt);
		else if (dynamicParts != null)
			for (int i = 0; i < Math.min(dynamicParts.length, n); i++)
				dynamicParts[i].readSync(pkt);
	}

	@Override
	public boolean evaluate() {
		updateOccl = false;
		if (unloaded) return false;
		long o = ~opaque;
		return occlude != (occlude =
			(o & 0xf99f_9009_9009_f99fL) == 0 &&
			((o & 0x0000_0660_0660_0000L) == 0 || isSealed(o))
		);
	}

	private static boolean isSealed(long bounds) {
		for (long f : GridPart.FACES)
			if ((GridPart.floodFill(bounds, bounds & f) & ~(f | 0x0000_0660_0660_0000L)) != 0)
				return false;
		return true;
	}

	@Override
	public void latchOut() {
		level.setBlock(worldPosition, (occlude ? GRID1 : GRID).defaultBlockState(), 2);
		// The block state change makes the client drop and recreate its BE, so the
		// preserved server-side parts have to be sent again with the new state.
		clientDirty(true);
	}

}
