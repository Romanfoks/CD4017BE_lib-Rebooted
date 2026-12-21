package cd4017be.lib.tileentity;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import static cd4017be.lib.network.Sync.GUI;
import java.util.ArrayList;
import cd4017be.lib.capability.IMultiFluidHandler;
import cd4017be.lib.container.ContainerFluidSupply;
import cd4017be.lib.container.IUnnamedContainerProvider;
import cd4017be.lib.network.IPlayerPacketReceiver;
import cd4017be.lib.network.Sync;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.fluids.FluidStack;
import java.util.function.Supplier;

/** @author CD4017BE */
public class FluidSupply extends BaseTileEntity
implements IMultiFluidHandler, IUnnamedContainerProvider, IPlayerPacketReceiver {

	public static int MAX_SLOTS = 12;

	public final ArrayList<Slot> slots = new ArrayList<>();
	@Sync(to=GUI) public int scroll;

	public FluidSupply(BlockEntityType<FluidSupply> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public int getTanks() {
		return MAX_SLOTS;
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		return tank < slots.size() ? slots.get(tank).stack : FluidStack.EMPTY;
	}

	@Override
	public void setFluidInTank(int tank, FluidStack stack) {
		if (tank < slots.size())
			if (stack.isEmpty()) slots.remove(tank);
			else slots.get(tank).stack = stack;
		else if (!stack.isEmpty()) slots.add(new Slot(stack));
	}

	@Override
	public int getTankCapacity(int tank) {
		return Integer.MAX_VALUE;
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		return true;
	}

	@Override
	public boolean shouldFill(int tank) {
		return true;
	}

	@Override
	public boolean shouldDrain(int tank) {
		return true;
	}

	@Override
	public int fill(FluidStack resource, FluidAction action) {
		int n = resource.getAmount();
		for (Slot s : slots) {
			if (!FluidStack.isSameFluidSameComponents(resource, s.stack)) continue;
			if (action.execute()) s.countIn += n;
			return n;
		}
		if (slots.size() >= MAX_SLOTS) return 0;
		if (action.execute()) {
			Slot s = new Slot(resource.copyWithAmount(1000));
			s.countIn = n;
			slots.add(s);
		}
		return n;
	}

	@Override
	public FluidStack drain(FluidStack resource, FluidAction action) {
		int n = resource.getAmount();
		for (Slot s : slots) {
			if (!FluidStack.isSameFluidSameComponents(resource, s.stack)) continue;
			n = Math.min(n, s.stack.getAmount());
			if (action.execute()) s.countOut += n;
			return s.stack.copyWithAmount(n);
		}
		return FluidStack.EMPTY;
	}

	@Override
	public FluidStack drain(int maxDrain, FluidAction action) {
		if (slots.isEmpty()) return FluidStack.EMPTY;
		Slot s = slots.get(0);
		int n = Math.min(maxDrain, s.stack.getAmount());
		if (action.execute()) s.countOut += n;
		return s.stack.copyWithAmount(n);
	}

	@Override
	public void storeState(CompoundTag nbt, int mode) {
		super.storeState(nbt, mode);
		ListTag list = new ListTag();
		var ra = level != null ? level.registryAccess() : net.minecraft.core.RegistryAccess.EMPTY;
		for(Slot s : slots) {
			CompoundTag tag = (CompoundTag) s.stack.save(ra);
			tag.putInt("in", s.countIn);
			tag.putInt("out", s.countOut);
			list.add(tag);
		}
		nbt.put("slots", list);
	}

	@Override
	public void loadState(CompoundTag nbt, int mode) {
		super.loadState(nbt, mode);
		slots.clear();
		var ra = level != null ? level.registryAccess() : net.minecraft.core.RegistryAccess.EMPTY;
		for(Tag tb : nbt.getList("slots", Tag.TAG_COMPOUND)) {
			CompoundTag tag = (CompoundTag)tb;
			Slot s = new Slot(FluidStack.parseOptional(ra, tag));
			s.countIn = tag.getInt("in");
			s.countOut = tag.getInt("out");
			slots.add(s);
		}
	}

	@Override
	public ContainerFluidSupply createMenu(int id, Inventory inv, Player player) {
		return new ContainerFluidSupply(id, inv, this);
	}

	@Override
	public void handlePlayerPacket(FriendlyByteBuf pkt, ServerPlayer sender)
	throws Exception {
		int cmd = pkt.readByte();
		if (cmd < 0) {
			scroll = pkt.readUnsignedByte();
			return;
		}
		boolean zero = cmd < 16;
		cmd = (cmd & 15) + scroll;
		if (cmd >= slots.size()) return;
		Slot s = slots.get(cmd);
		if (zero) {
			s.countIn = 0;
			s.countOut = 0;
		} else if (s.countIn < s.countOut) {
			s.countOut -= s.countIn;
			s.countIn = 0;
		} else {
			s.countIn -= s.countOut;
			s.countOut = 0;
		}
	}


	public static class Slot implements Supplier<Object[]> {

		public FluidStack stack;
		public int countOut, countIn;

		public Slot(FluidStack stack) {
			this.stack = stack;
		}

		@Override
		public Object[] get() {
			return new Object[] {
				countIn, countOut
			};
		}

	}

}
