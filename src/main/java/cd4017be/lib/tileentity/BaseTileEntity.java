package cd4017be.lib.tileentity;

import static java.lang.Double.NaN;

import java.util.function.Consumer;

import javax.annotation.Nullable;

import cd4017be.lib.block.OrientedBlock;
import cd4017be.lib.network.INBTSynchronized;
import cd4017be.lib.util.Orientation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunk.EntityCreationType;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.capabilities.BlockCapability;

import static cd4017be.lib.network.Sync.*;

/** @author CD4017BE */
public class BaseTileEntity extends BlockEntity implements INBTSynchronized {

	private LevelChunk chunk;
	public boolean unloaded = true;
	protected boolean redraw, sent;

	public BaseTileEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	/** whether this BlockEntity is currently not part of the loaded world and therefore shouldn't perform any actions */
	public boolean unloaded() {
		return unloaded;
	}

	public LevelChunk getChunk() {
		if (chunk == null)
			chunk = (LevelChunk)level.getChunk(worldPosition.getX() >> 4, worldPosition.getZ() >> 4, ChunkStatus.FULL, false);
		return chunk;
	}

	/** Tells the game that this BlockEntity has changed state that needs saving to disk. */
	public void saveDirty() {
		if (unloaded) return;
		setChanged();
	}

	/** Tells the game that this BlockEntity has changed state that needs to be sent to clients.
	 * @param redraw whether client should do render update as well */
	public void clientDirty(boolean redraw) {
		if(unloaded) return;
		if(sent) this.redraw = sent = false;
		this.redraw |= redraw;
		BlockState state = getBlockState();
		level.sendBlockUpdated(worldPosition, state, state, 2);
		saveDirty();
	}

	/** redraw flag from {@link #clientDirty(boolean)} */
	public static final int REDRAW = 16;

	@Override
	protected void saveAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
		storeState(nbt, SAVE);
		super.saveAdditional(nbt, registries);
	}

	@Override
	protected void loadAdditional(CompoundTag nbt, HolderLookup.Provider registries) {
		super.loadAdditional(nbt, registries);
		loadState(nbt, SAVE);
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag nbt = super.getUpdateTag(registries);
		storeState(nbt, CLIENT);
		return nbt;
	}

	/** 1.21 replacement for the old {@code readUpdateTag}.
	 * The default implementation would route this through {@link #loadAdditional},
	 * which uses SAVE semantics and must not be used for client sync data. */
	@Override
	public void handleUpdateTag(CompoundTag nbt, HolderLookup.Provider registries) {
		loadState(nbt, CLIENT);
		refreshRender();
	}

	/**Refresh both the dynamic model data and the chunk section that contains it.
	 * {@link #requestModelDataUpdate()} alone only updates the cache; without a
	 * section redraw the new quads stay invisible until the chunk is rebuilt. */
	@OnlyIn(Dist.CLIENT)
	protected void refreshRender() {
		if (!(level instanceof ClientLevel clientLevel)) return;
		requestModelDataUpdate();
		// The block state does not change when microblocks are added, so
		// setBlocksDirty(pos, state, state) would be ignored by the renderer.
		// LevelRenderer expects section coordinates, not block coordinates.
		clientLevel.setSectionDirtyWithNeighbors(
			net.minecraft.core.SectionPos.blockToSectionCoord(worldPosition.getX()),
			net.minecraft.core.SectionPos.blockToSectionCoord(worldPosition.getY()),
			net.minecraft.core.SectionPos.blockToSectionCoord(worldPosition.getZ())
		);
	}

	/** Kept for source compatibility with the 1.16.5 API. */
	public void readUpdateTag(CompoundTag nbt, HolderLookup.Provider registries) {
		handleUpdateTag(nbt, registries);
	}

	/** Create the 1.21 update packet carrying the synchronizer state. */
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		CompoundTag nbt = new CompoundTag();
		int i = SYNC | (redraw ? REDRAW : 0);
		storeState(nbt, i);
		if(nbt.isEmpty()) return null;
		sent = true;
		return ClientboundBlockEntityDataPacket.create(this, (be, reg) -> nbt);
	}

	@Override
	public void onDataPacket(
		Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries
	) {
		CompoundTag nbt = pkt.getTag();
		loadState(nbt, SYNC);
		refreshRender();
	}

	/** Kept for source compatibility with the 1.16.5 API. */
	public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt) {
		onDataPacket(net, pkt, RegistryAccess.EMPTY);
	}

	protected void clearCache() {}

	/**{@inheritDoc}<br>
	 * WARNING: only called server side! */
	@Override
	public void onLoad() {
		if (!unloaded) clearCache();
		unloaded = false;
	}

	/** Called when this BlockEntity is removed from the world be it by breaking, replacement or chunk unloading. */
	protected void onUnload() {}

	@Override
	public void onChunkUnloaded() {
		chunk = null;
		unloaded = true;
		onUnload();
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		chunk = null;
		unloaded = true;
		onUnload();
	}

	/**For {@link #getRenderBoundingBox()} to always fail the visibility check. */
	public static final AABB DONT_RENDER
	= new AABB(NaN, NaN, NaN, NaN, NaN, NaN);

	@OnlyIn(Dist.CLIENT)
	public AABB getRenderBoundingBox() {
		// just skip all the ugly hard-coding in superclass
		return new AABB(worldPosition);
	}

	public Orientation orientation() {
		BlockState state = getBlockState();
		Block block = state.getBlock();
		if (block instanceof OrientedBlock)
			return state.getValue(((OrientedBlock<?>)block).orientProp);
		return Orientation.S12;
	}

	public @Nullable LevelChunk getChunk(BlockPos pos, boolean loadChunks) {
		int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
		ChunkPos cp = getChunk().getPos();
		return cx == cp.x && cz == cp.z ? chunk
			: (LevelChunk)level.getChunk(cx, cz, ChunkStatus.FULL, loadChunks);
	}

	/** This method has faster performance than {@link Level#getBlockState(BlockPos)}
	 * for <b>pos</b> within the same chunk.
	 * @param pos
	 * @param loadChunks whether to hot-load chunks if necessary
	 * @return the BlockState at <b>pos</b> */
	public BlockState getBlockState(BlockPos pos, boolean loadChunks) {
		if(level.isOutsideBuildHeight(pos)) return Blocks.VOID_AIR.defaultBlockState();
		LevelChunk c = getChunk(pos, loadChunks);
		return c != null ? c.getBlockState(pos) : Blocks.VOID_AIR.defaultBlockState();
	}

	/** This method has faster performance than {@link Level#getBlockState(BlockPos)}
	 * for <b>pos</b> within the same chunk.
	 * @param pos
	 * @param loadChunks whether to hot-load chunks if necessary
	 * @return the BlockEntity at <b>pos</b> */
	public @Nullable BlockEntity getTileEntity(BlockPos pos, boolean loadChunks) {
		if(level.isOutsideBuildHeight(pos)) return null;
		LevelChunk c = getChunk(pos, loadChunks);
		return c != null ? c.getBlockEntity(pos, EntityCreationType.IMMEDIATE) : null;
	}

	public @Nullable BlockEntity getNeighborTileEntity(Direction side, boolean loadChunks) {
		return getTileEntity(worldPosition.relative(side), loadChunks);
	}

	/** Get a neighboring block capability (NeoForge 1.21 style).
	 * @param side side of this tile to get neighboring capability for
	 * @param cap the capability type
	 * @param context capability context
	 * @return capability or {@code empty} */
	public <T, C> T getNeighborCapability(Direction side, BlockCapability<T, C> cap, C context, T empty) {
		T value = level.getCapability(cap, worldPosition.relative(side), context);
		return value != null ? value : empty;
	}

	/** Cache a neighboring block capability. Invalidation listeners are handled by NeoForge's cache. */
	public <T, C> boolean updateNeighborCapability(Direction side, BlockCapability<T, C> cap, C context, Consumer<T> cache, T empty) {
		T value = level.getCapability(cap, worldPosition.relative(side), context);
		cache.accept(value != null ? value : empty);
		return value != null;
	}

	protected void onNeighbourRemoved(Direction side) {}

	/** Indicates that the implementing BlockEntity should receive server side update ticks.
	 * @author CD4017BE */
	public interface TickableServer {
		void tickServer(Level world, BlockPos pos, BlockState state);
	}

	/** Indicates that the implementing BlockEntity should receive client side update ticks.
	 * @author CD4017BE */
	public interface TickableClient {
		void tickClient(Level world, BlockPos pos, BlockState state);
	}

}
