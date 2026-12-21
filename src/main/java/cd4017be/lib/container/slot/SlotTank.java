package cd4017be.lib.container.slot;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 *
 * @author CD4017BE
 */
public class SlotTank extends SlotItemHandler {

	public SlotTank(IItemHandler inv, int slot, int x, int y){
		super(inv, slot, x, y);
	}

	@Override
	public boolean mayPlace(ItemStack item) {
		return FluidUtil.getFluidHandler(item) != null;
	}

}
