package cd4017be.lib.templates;

import java.util.Optional;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.core.component.DataComponents;

/**NBT-aware shaped crafting recipe.
 * @author CD4017BE (ported) */
public class NBTRecipe extends ShapedRecipe {

	private final String[] nbtVars;
	private final byte[] addTypes;

	/** Like a normal ShapedOreRecipe.
	 * plus: The specified NBT-Tags will be applied to the recipe result.
	 * Format for nbtTypes: "#tagname, +tagname, ..."
	 * apply types: {# = override value, + = add values, < = min value, > = max value, = = clear all nbt unless tags are equal on all ingredients}
	 */
	public NBTRecipe(String name, String group, int w, int h, NonNullList<Ingredient> in, ItemStack out, String nbtTypes) {
		super(group, CraftingBookCategory.MISC,
			new ShapedRecipePattern(w, h, in, Optional.empty()), out);
		this.nbtVars = nbtTypes.split(",");
		this.addTypes = new byte[this.nbtVars.length];
		for (int i = 0; i < nbtVars.length; i++) {
			String s = nbtVars[i].trim();
			if (s.startsWith("#")) addTypes[i] = 0; //override
			else if (s.startsWith("+")) addTypes[i] = 1; //add
			else if (s.startsWith(">")) addTypes[i] = 3; //max value
			else if (s.startsWith("<")) addTypes[i] = 4; //min value
			else if (s.startsWith("=")) addTypes[i] = 5; //only use when equal
			else {
				addTypes[i] = 0; //override
				nbtVars[i] = s;
				continue;
			}
			nbtVars[i] = s.substring(1);
		}
	}

	@Override
	public ItemStack assemble(CraftingInput inv, net.minecraft.core.HolderLookup.Provider registries) {
		ItemStack out = this.getResultItem(registries).copy();
		CompoundTag nbt = getTag(out);
		for (int i = 0; i < inv.size(); i++) {
			ItemStack stack = inv.getItem(i);
			CompoundTag stackNbt = getTag(stack);
			if (stackNbt != null)
				for (int j = 0; j < nbtVars.length; j++)
					if (stackNbt.contains(nbtVars[j]) && !applyTag(nbt, stackNbt.get(nbtVars[j]), j, out.getCount())) {
						out.remove(DataComponents.CUSTOM_DATA);
						return out;
					}
		}
		setTag(out, nbt);
		return out;
	}

	private static CompoundTag getTag(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? null : data.copyTag();
	}

	private static void setTag(ItemStack stack, CompoundTag tag) {
		if (tag == null || tag.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
		else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
	}

	private boolean applyTag(CompoundTag nbt, Tag tag, int idx, int stacksize) {
		String var = nbtVars[idx];
		byte type = addTypes[idx];
		if (type == 0){
			if (!nbt.contains(var)) nbt.put(var, tag);
		} else if (type == 5) {
			if (!nbt.contains(var)) nbt.put(var, tag);
			else return nbt.get(var).equals(tag);
		} else if (tag instanceof ByteTag) {
			nbt.putByte(var, (byte)this.applyValue(nbt.getByte(var), ((ByteTag)tag).getAsByte(), type, stacksize));
		} else if (tag instanceof ShortTag) {
			nbt.putShort(var, (short)this.applyValue(nbt.getShort(var), ((ShortTag)tag).getAsShort(), type, stacksize));
		} else if (tag instanceof IntTag) {
			nbt.putInt(var, (int)this.applyValue(nbt.getInt(var), ((IntTag)tag).getAsInt(), type, stacksize));
		} else if (tag instanceof LongTag) {
			nbt.putLong(var, (long)this.applyValue(nbt.getLong(var), ((LongTag)tag).getAsLong(), type, stacksize));
		} else if (tag instanceof FloatTag) {
			nbt.putFloat(var, (float)this.applyValue(nbt.getFloat(var), ((FloatTag)tag).getAsFloat(), type, stacksize));
		} else if (tag instanceof DoubleTag) {
			nbt.putDouble(var, this.applyValue(nbt.getDouble(var), ((DoubleTag)tag).getAsDouble(), type, stacksize));
		} else nbt.put(var, tag);
		return true;
	}

	private double applyValue(double old, double v, byte type, int stacksize) {
		switch (type) {
			case 1: return old + v / (double)stacksize;
			case 2: return Math.max(old, v);
			case 3: return Math.min(old, v);
			default: return v;
		}
	}

}
