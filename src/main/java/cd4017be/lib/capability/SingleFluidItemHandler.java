package cd4017be.lib.capability;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Minimal single-fluid item handler compatible with 1.21.1 data components.
 * Stores fluid amount in a custom tag key (legacy-friendly) and exposes IFluidHandlerItem.
 */
public class SingleFluidItemHandler implements IFluidHandlerItem {

	protected final ItemStack container;
	protected final int capacity;
	protected final net.minecraft.world.level.material.Fluid type;
	protected final String tag;

	public SingleFluidItemHandler(ItemStack item, int cap, net.minecraft.world.level.material.Fluid type, String tag) {
		this.container = item;
		this.capacity = cap;
		this.type = type;
		this.tag = tag;
	}

	@Override
	public ItemStack getContainer() {
		return container;
	}

	public FluidStack getFluid() {
		CompoundTag nbt = container.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
		return new FluidStack(type, nbt.getInt(tag));
	}

	protected void setFluid(FluidStack fluid) {
		int n = fluid == null || fluid.isEmpty() ? 0 : fluid.getAmount();
		CustomData.update(DataComponents.CUSTOM_DATA, container, t -> t.putInt(tag, n));
	}

	@Override
	public int getTanks() {
		return 1;
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		return getFluid();
	}

	@Override
	public int getTankCapacity(int tank) {
		return capacity;
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		return stack.getFluid() == type;
	}

	@Override
	public int fill(FluidStack resource, FluidAction action) {
		if (resource.isEmpty() || resource.getFluid() != type) return 0;
		FluidStack contained = getFluid();
		int fillAmount = Math.min(capacity - contained.getAmount(), resource.getAmount());
		if (fillAmount <= 0) return 0;
		if (action.execute()) {
			contained = new FluidStack(type, contained.getAmount() + fillAmount);
			setFluid(contained);
		}
		return fillAmount;
	}

	@Override
	public FluidStack drain(FluidStack resource, FluidAction action) {
		if (resource.isEmpty() || resource.getFluid() != type) return FluidStack.EMPTY;
		return drain(resource.getAmount(), action);
	}

	@Override
	public FluidStack drain(int maxDrain, FluidAction action) {
		if (maxDrain <= 0) return FluidStack.EMPTY;
		FluidStack contained = getFluid();
		int drain = Math.min(contained.getAmount(), maxDrain);
		if (drain <= 0) return FluidStack.EMPTY;
		FluidStack drained = new FluidStack(type, drain);
		if (action.execute()) {
			int rem = contained.getAmount() - drain;
			if (rem <= 0) setContainerToEmpty();
			else setFluid(new FluidStack(type, rem));
		}
		return drained;
	}

	protected void setContainerToEmpty() {
		CustomData.update(DataComponents.CUSTOM_DATA, container, t -> t.putInt(tag, 0));
	}
}
