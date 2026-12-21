package cd4017be.lib.capability;

import cd4017be.lib.container.slot.SlotFluidHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/**The fluid equivalent of {@link IItemHandlerModifiable}, mainly used for {@link SlotFluidHandler} on client side.
 * @author CD4017BE */
public interface IFluidHandlerModifiable extends IFluidHandler {

	void setFluidInTank(int tank, FluidStack stack);

}
