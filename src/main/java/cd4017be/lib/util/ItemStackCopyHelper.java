package cd4017be.lib.util;

import net.minecraft.world.item.ItemStack;

/**Compatibility helpers for the pre-1.20.5 ItemHandlerHelper methods.
 * @author CD4017BE (ported) */
public final class ItemStackCopyHelper {

	private ItemStackCopyHelper() {}

	/** @return a copy of the stack with the given count. */
	public static ItemStack copyStackWithSize(ItemStack stack, int size) {
		return stack.copyWithCount(size);
	}

}
