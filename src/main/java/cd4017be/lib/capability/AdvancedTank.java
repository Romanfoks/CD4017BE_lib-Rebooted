package cd4017be.lib.capability;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;

/**
 * IFluidHandler implementation for a single tank with integrated FluidContainer fill/drain mechanism.
 * @author cd4017be
 */
public class AdvancedTank extends AbstractInventory implements IFluidHandlerModifiable {
	/**owner */
	public final BlockEntity tile;
	/**stored fluid */
	public FluidStack fluid;
	/**internal fluid container slot */
	public ItemStack cont;
	/**whether the fluid type is (permanently) hard-fixed */
	public final boolean fixed;
	/**true = fill, false = drain fluid containers */
	public boolean output;
	/**whether the fluid type is currently locked */
	public boolean lock;
	/**[mB] capacity of the tank */
	public int cap;
	/**fill state required to transpose fluid container */
	private int need;

	/**
	 * creates a tank that allows any fluid type
	 * @param cap capacity
	 * @param out whether this is considered as output tank
	 */
	public AdvancedTank(BlockEntity tile, int cap, boolean out) {
		this(tile, cap, out, null);
	}

	/**
	 * creates a tank that is permanently locked to the given fluid type
	 * @param cap capacity
	 * @param out whether this is considered as output tank
	 * @param type fluid type to lock to
	 */
	public AdvancedTank(BlockEntity tile, int cap, boolean out, Fluid type) {
		this.tile = tile;
		this.cap = cap;
		this.output = out;
		this.need = out ? Integer.MAX_VALUE : Integer.MIN_VALUE;
		this.fixed = type != null;
		this.lock = fixed;
		this.fluid = fixed ? new FluidStack(type, 0) : FluidStack.EMPTY;
		this.cont = ItemStack.EMPTY;
	}

	private static RegistryAccess regAccess(BlockEntity tile) {
		return tile.getLevel() != null ? tile.getLevel().registryAccess() : RegistryAccess.EMPTY;
	}

	/**
	 * for changing the lock state during operation
	 * @param lock the new fluid type lock state
	 */
	public void setLock(boolean lock) {
		if (fixed) return;
		if (lock) this.lock = !fluid.isEmpty();
		else {
			this.lock = false;
			if (fluid.isEmpty())
				fluid = FluidStack.EMPTY;
		}
	}

	/**
	 * for changing the I/O direction during operation
	 * @param out the new I/O direction for fluid containers
	 */
	public void setOut(boolean out) {
		if (out != output) {
			output = out;
			if (out) fillContainer();
			else drainContainer();
		}
	}

	@SuppressWarnings("resource")
	@Override
	public void setStackInSlot(int slot, ItemStack stack) {
		cont = stack;
		if (tile.getLevel() == null || tile.getLevel().isClientSide) return;
		if (output) fillContainer();
		else drainContainer();
		tile.setChanged();
	}

	@Override
	public int getSlots() {
		return 1;
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		return cont;
	}

	@Override
	public int getTanks() {
		return 1;
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		return fluid;
	}

	@Override
	public int getTankCapacity(int tank) {
		return cap;
	}

	@Override
	public void setFluidInTank(int tank, FluidStack stack) {
		this.fluid = stack;
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		return !fixed || FluidStack.isSameFluid(fluid, stack);
	}

	@Override
	public int fill(FluidStack res, FluidAction action) {
		if (fluid.isEmpty()) {
			int m = Math.min(res.getAmount(), cap);
			if (action.execute()) {
				fluid = res.copyWithAmount(m);
				if (output && m >= need) fillContainer();
				tile.setChanged();
			}
			return m;
		} else if (FluidStack.isSameFluidSameComponents(fluid, res)) {
			int m = Math.min(res.getAmount(), cap - fluid.getAmount());
			if (m != 0 && action.execute()) increment(m);
			return m;
		} else return 0;
	}

	@Override
	public FluidStack drain(FluidStack res, FluidAction action) {
		if (fluid.isEmpty() || !FluidStack.isSameFluidSameComponents(fluid, res))
			return FluidStack.EMPTY;
		int m = Math.min(res.getAmount(), fluid.getAmount());
		FluidStack ret = fluid.copyWithAmount(m);
		if (action.execute()) decrement(m);
		return ret;
	}

	@Override
	public FluidStack drain(int m, FluidAction action) {
		if (fluid.isEmpty()) return FluidStack.EMPTY;
		if (fluid.getAmount() < m) m = fluid.getAmount();
		FluidStack ret = fluid.copyWithAmount(m);
		if (action.execute()) decrement(m);
		return ret;
	}

	/**
	 * @return [mB] stored fluid amount
	 */
	public int amount() {
		return fluid.getAmount();
	}

	/**
	 * @return [mB] remaining free capacity
	 */
	public int free() {
		return cap - fluid.getAmount();
	}

	/**
	 * WARNING: contained fluid must not be null!
	 * @param n [mB] amount to increment the contained fluid by
	 */
	public void increment(int n) {
		fluid.setAmount(n += fluid.getAmount());
		if (output && n >= need) fillContainer();
		tile.setChanged();
	}

	/**
	 * WARNING: contained fluid must not be null!
	 * @param n [mB] amount to decrement the contained fluid by
	 */
	public void decrement(int n) {
		fluid.setAmount(n = fluid.getAmount() - n);
		if (n <= 0 && !lock) fluid = FluidStack.EMPTY;
		if (!output && n <= need) drainContainer();
		tile.setChanged();
	}

	/**
	 * Fills the currently held fluid container from the tank.<br>
	 * This operation is automatically performed by the tank on changes.
	 */
	public void fillContainer() {
		need = Integer.MAX_VALUE;
		if (cont.isEmpty()) return;
		if (fluid.isEmpty()) {
			need = 0;
			return;
		}
		var acc = cont.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
		if (acc == null) return;
		fluid.shrink(acc.fill(fluid.copy(), EXECUTE));
		int n = fluid.getAmount();
		int m = acc.fill(fluid.copyWithAmount(cap), SIMULATE);
		if (m > 0) need = m;
		if (n <= 0 && !lock) fluid = FluidStack.EMPTY;
		cont = acc.getContainer();
	}

	/**
	 * Drains the currently held fluid container into the tank.<br>
	 * This operation is automatically performed by the tank on changes.
	 */
	public void drainContainer() {
		need = Integer.MIN_VALUE;
		var acc = cont.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM);
		if (acc == null) return;
		if (fluid.isEmpty()) {
			fluid = acc.drain(cap, EXECUTE);
			if (fluid.isEmpty()) {
				cont = acc.getContainer();
				return;
			}
		} else {
			FluidStack res = acc.drain(fluid.copyWithAmount(cap - fluid.getAmount()), EXECUTE);
			if (!res.isEmpty()) fluid.grow(res.getAmount());
		}
		FluidStack res = acc.drain(fluid.copyWithAmount(cap), SIMULATE);
		if (!res.isEmpty()) need = cap - res.getAmount();
		cont = acc.getContainer();
	}

	/**
	 * @return whether the tank currently tries to fill/drain a fluid container
	 */
	public boolean transposing() {
		return output ? need <= cap : need >= 0;
	}

	public void readNBT(CompoundTag nbt) {
		if (fixed) fluid.setAmount(nbt.getInt("Amount"));
		else {
			fluid = FluidStack.parseOptional(regAccess(tile), nbt);
			lock = nbt.getBoolean("lock") && !fluid.isEmpty();
		}
		cont = ItemStack.parseOptional(regAccess(tile), nbt.getCompound("cont"));
		// legacy fallback for old single-stack format
		if (cont.isEmpty() && nbt.contains("id")) cont = ItemStack.parseOptional(regAccess(tile), nbt);
		if (!cont.isEmpty()) need = output ? 0 : cap;
	}

	public CompoundTag writeNBT(CompoundTag nbt) {
		if (!fluid.isEmpty()) fluid.save(regAccess(tile), nbt);
		else nbt.remove("FluidName");
		if (!cont.isEmpty()) nbt.put("cont", cont.save(regAccess(tile)));
		else nbt.remove("cont");
		nbt.putBoolean("lock", lock);
		return nbt;
	}

	public int getComparatorValue() {
		int n = fluid.getAmount();
		return n <= 0 ? 0 : (int)((long)n * 14 / cap) + 1;
	}

}
