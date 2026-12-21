package cd4017be.lib.util;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**Compatibility helpers for the 1.20.5+ item NBT / data component migration.
 * @author CD4017BE (ported) */
public final class ItemStackCompat {

	private ItemStackCompat() {}

	public static ItemStack read(HolderLookup.Provider provider, CompoundTag tag) {
		// ItemStack.parse logs a noisy error for empty or malformed component tags.
		// Most of these calls are optional payload lookups, so treat them as empty.
		if (tag == null || tag.isEmpty() || !tag.contains("id")) return ItemStack.EMPTY;
		return ItemStack.parse(provider, tag).orElse(ItemStack.EMPTY);
	}

	public static CompoundTag write(HolderLookup.Provider provider, ItemStack stack) {
		Tag tag = stack.save(provider);
		return tag instanceof CompoundTag compound ? compound : new CompoundTag();
	}

	public static void writeInto(CompoundTag target, HolderLookup.Provider provider, ItemStack stack) {
		CompoundTag tag = write(provider, stack);
		for (String key : tag.getAllKeys()) target.put(key, tag.get(key));
	}

}
