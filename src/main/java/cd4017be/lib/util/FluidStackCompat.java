package cd4017be.lib.util;

import java.util.Optional;

import net.minecraft.nbt.NbtOps;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.fluids.FluidStack;

/**Compatibility helpers for the 1.21 fluid component migration.
 * @author CD4017BE (ported) */
public final class FluidStackCompat {

	private FluidStackCompat() {}

	public static FluidStack read(HolderLookup.Provider provider, CompoundTag tag) {
		return FluidStack.parseOptional(provider, tag);
	}

	public static CompoundTag write(HolderLookup.Provider provider, FluidStack stack) {
		Optional<Tag> tag = FluidStack.CODEC.encodeStart(
			provider.createSerializationContext(NbtOps.INSTANCE), stack
		).resultOrPartial(error -> {});
		return tag.orElseGet(CompoundTag::new) instanceof CompoundTag compound
			? compound : new CompoundTag();
	}

}
