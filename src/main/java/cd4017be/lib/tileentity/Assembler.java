package cd4017be.lib.tileentity;

import net.minecraft.core.BlockPos;
import static cd4017be.lib.Lib.CFG_SERVER;
import static cd4017be.lib.network.Sync.GUI;
import static cd4017be.lib.network.Sync.SAVE;
import static cd4017be.lib.network.Sync.Type.*;
import static cd4017be.lib.util.ItemFluidUtil.*;
import static java.lang.Math.min;
import static cd4017be.lib.util.ItemStackCopyHelper.copyStackWithSize;
import static net.neoforged.neoforge.items.ItemHandlerHelper.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import cd4017be.api.grid.GridPart;
import cd4017be.api.grid.IGridItem;
import cd4017be.lib.Content;
import cd4017be.lib.block.BlockTE;
import cd4017be.lib.block.BlockTE.ITEBreak;
import cd4017be.lib.container.ContainerAssembler;
import cd4017be.lib.container.IUnnamedContainerProvider;
import cd4017be.lib.network.Sync;
import cd4017be.lib.tileentity.BaseTileEntity.TickableServer;
import cd4017be.lib.util.ItemFluidUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.RangedWrapper;

/**@author CD4017BE */
public class Assembler extends BaseTileEntity
implements TickableServer, IItemHandlerModifiable, IUnnamedContainerProvider, ITEBreak {

	final ArrayList<ItemStack> disassembly = new ArrayList<>();
	/** 0: disassemble, 1: replicate, 2...22: parts */
	final ItemStack[] inventory = new ItemStack[23];
	ItemStack[] assembly;
	short[] counts;
	@Sync
	public long hasSlot;
	@Sync(type = Fix)
	public final byte[] refs = new byte[23];
	@Sync(type = I16)
	public int maxDA, remDA, maxASS, countASS;
	@Sync(type = I8)
	public int idxDA, t;
	boolean canDA = true, updateASS = true;
	final IItemHandler inv_main, inv_out, inv_top;

	public Assembler(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
		Arrays.fill(inventory, ItemStack.EMPTY);
		inv_main = new InvMain();
		inv_out = new InvOut();
		inv_top = new RangedWrapper(this, 1, 2);
	}

	@Override
	public void tickServer(Level world, BlockPos pos, BlockState state) {
		if (--t > 0) return;
		t = 5;
		ItemStack stack;
		if (!disassembly.isEmpty()) {
			if (--idxDA < 0) idxDA = disassembly.size() - 1;
			stack = disassembly.get(idxDA);
			remDA -= stack.getCount();
			stack = insertItemStacked(this, stack, false);
			if (stack.isEmpty()) disassembly.remove(idxDA);
			else {
				remDA += stack.getCount();
				disassembly.set(idxDA, stack);
			}
		} else if (canDA && disassemble(stack = inventory[0])) {
			stack.shrink(1);
			maxDA = 0;
			for (ItemStack stack1 : disassembly)
				maxDA += stack1.getCount();
			remDA = maxDA;
		} else {
			canDA = false;
			remDA = 0;
		}
		if (!updateASS || counts == null) return;
		updateASS = false;
		int n = 0, j = 2;
		for (int i = 0; i < counts.length; i++) {
			int m = counts[i];
			if (m >= 0) continue;
			n += m;
			if ((hasSlot >> i & 1) != 0) continue;
			for (; j < 23; j++) {
				if (refs[j] >= 0) continue;
				refs[j] = (byte)(i + 1);
				(inventory[j] = assembly[i].copy()).setCount(1);
				hasSlot |= 1L << i;
				break;
			}
		}
		countASS = maxASS + n;
		if (n < 0) return;
		stack = inventory[1];
		if (stack.getCount() > stack.getMaxStackSize()) return;
		stack.grow(1);
		for (int i = 0; i < counts.length; i++)
			counts[i] -= assembly[i].getCount();
		hasSlot = 0;
		updateASS = true;
	}

	private boolean disassemble(ItemStack stack) {
		Item item = stack.getItem();
		if (item == Items.AIR) return false;
		if (item != Content.grid) {
			if (!CFG_SERVER.canCutBlocks.get()) return false;
			stack = Content.microblock.convert(stack, level, worldPosition);
			if (stack.isEmpty()) return false;
			disassembly.add(stack);
			return true;
		}
		CompoundTag teData = stack.getOrDefault(
			net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA,
			net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
		if (teData == null) return false;
		ListTag list = teData.getList("parts", Tag.TAG_COMPOUND);
		int j0 = disassembly.size();
		parts: for (int i = 0; i < list.size(); i++) {
			GridPart part = GridPart.load(null, list.getCompound(i), SAVE);
			if (part == null) continue;
			if (part.dissassemble(level, worldPosition)) {
				CompoundTag nbt = new CompoundTag();
				part.storeState(nbt, SAVE);
				list.set(i, nbt);
			}
			if ((stack = part.asItemStack()).isEmpty()) continue;
			for (int j = j0, j1 = disassembly.size(); j < j1; j++) {
				ItemStack stack1 = disassembly.get(j);
				if (ItemStack.isSameItemSameComponents(stack, stack1)) {
					stack1.grow(stack.getCount());
					continue parts;
				}
			}
			disassembly.add(stack);
		}
		return true;
	}

	private void cancelAssemble() {
		if (assembly == null) return;
		for (int i = 0; i < counts.length; i++) {
			ItemStack stack = assembly[i];
			stack.grow(counts[i]);
			int n = stack.getCount();
			if (n <= 0) continue;
			disassembly.add(stack);
			remDA += n;
			maxDA += n;
		}
		for (int i = 2; i < 23; i++) {
			if (refs[i] == 0) continue;
			inventory[i] = ItemStack.EMPTY;
			refs[i] = 0;
		}
		assembly = null;
		counts = null;
		hasSlot = 0;
		updateASS = false;
		countASS = 0;
	}

	private void startAssemble(ItemStack stack) {
		int l = disassembly.size();
		if (!CFG_SERVER.canReplicate.get() || !disassemble(stack)) return;
		List<ItemStack> list = disassembly.subList(l, disassembly.size());
		assembly = list.toArray(new ItemStack[l = list.size()]);
		list.clear();
		counts = new short[l];
		for (int j = 2; j < 23; j++) {
			stack = inventory[j];
			int n = stack.getCount();
			for (int i = 0; n > 0 && i < l; i++) {
				if (!ItemStack.isSameItemSameComponents(stack, assembly[i])) continue;
				counts[i] += n;
				inventory[j] = ItemStack.EMPTY;
				n = 0;
			}
			if (n > 0) continue;
			refs[j] = -1;
		}
		hasSlot = 0;
		maxASS = countASS = 0;
		for (int i = 0; i < l; i++) {
			int m = assembly[i].getCount();
			maxASS += m;
			countASS += m;
			int n = counts[i] -= m;
			if (n < 0) countASS += n;
		}
		updateASS = true;
	}

	private ItemStack insertAssemble(int slot, ItemStack stack, boolean simulate) {
		int ref = refs[slot] - 1;
		if (ref < 0) return stack;
		ItemStack stack1 = assembly[ref];
		if (!ItemStack.isSameItemSameComponents(stack, stack1)) return stack;
		if (simulate) return ItemStack.EMPTY;
		int n = stack.getCount();
		countASS += n;
		n = counts[ref] += n;
		if (n >= 0) {
			countASS -= n;
			inventory[slot] = ItemStack.EMPTY;
			refs[slot] = -1;
			updateASS = true;
		}
		return ItemStack.EMPTY;
	}

	@Override
	public int getSlots() {
		return 23;
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		return inventory[slot];
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		if (!isItemValid(slot, stack)) return stack;
		if (refs[slot] != 0)
			return insertAssemble(slot, stack, simulate);
		ItemStack stack0 = inventory[slot];
		int n = stack0.getCount();
		int m = min(stack.getMaxStackSize() - n, stack.getCount());
		if (m <= 0 || n > 0 && !ItemStack.isSameItemSameComponents(stack0, stack)) return stack;
		if (!simulate) {
			if (n > 0) stack0.grow(m);
			else {
				(inventory[slot] = stack.copy()).setCount(m);
				canDA |= slot == 0;
				if (slot == 1) startAssemble(stack);
			}
		}
		return copyStackWithSize(stack, stack.getCount() - m);
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		if (refs[slot] != 0) return ItemStack.EMPTY;
		ItemStack stack = inventory[slot];
		amount = min(amount, stack.getCount());
		if (amount <= 0) return ItemStack.EMPTY;
		if (simulate) return copyStackWithSize(stack, amount);
		if (amount >= stack.getCount()) {
			inventory[slot] = ItemStack.EMPTY;
			if (slot == 1)
				cancelAssemble();
			else if (slot != 0 && assembly != null) {
				refs[slot] = -1;
				updateASS = true;
			}
			return stack;
		}
		updateASS |= slot == 1;
		return stack.split(amount);
	}

	@Override
	public int getSlotLimit(int slot) {
		return 64;
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		return slot < 2 ^ stack.getItem() instanceof IGridItem;
	}

	@Override
	public void setStackInSlot(int slot, ItemStack stack) {
		inventory[slot] = stack;
	}

	@Override
	public void storeState(CompoundTag nbt, int mode) {
		super.storeState(nbt, mode);
		if ((mode & SAVE) != 0) {
			nbt.put("inv", saveInventory(inventory));
			ListTag list = new ListTag();
			for (ItemStack stack : disassembly)
				list.add(saveItemHighRes(stack));
			nbt.put("disass", list);
			if (assembly != null) {
				list = new ListTag();
				for (int i = 0; i < assembly.length; i++) {
					CompoundTag tag = saveItemHighRes(assembly[i]);
					tag.putShort("fill", counts[i]);
					list.add(tag);
				}
				nbt.put("assembly", list);
			}
		}
	}

	@Override
	public void loadState(CompoundTag nbt, int mode) {
		super.loadState(nbt, mode);
		if ((mode & SAVE) != 0) {
			loadInventory(nbt.getList("inv", Tag.TAG_COMPOUND), inventory);
			ListTag list = nbt.getList("disass", Tag.TAG_COMPOUND);
			disassembly.clear();
			for (int i = 0; i < list.size(); i++)
				disassembly.add(loadItemHighRes(list.getCompound(i)));
			if (nbt.contains("assembly", Tag.TAG_LIST)) {
				list = nbt.getList("assembly", Tag.TAG_COMPOUND);
				int l = list.size();
				assembly = new ItemStack[l];
				counts = new short[l];
				for (int i = 0; i < l; i++) {
					CompoundTag tag = list.getCompound(i);
					counts[i] = tag.getShort("fill");
					assembly[i] = loadItemHighRes(tag);
				}
			} else assembly = null;
		}
	}

	@Override
	public ContainerAssembler createMenu(int id, Inventory inv, Player player) {
		return new ContainerAssembler(id, inv, this, this);
	}

	@Sync(to = GUI)
	public float progressDA() {
		return -(float)remDA / (float)maxDA;
	}

	@Sync(to = GUI)
	public float progressASS() {
		return -(float)countASS / (float)maxASS;
	}

	public short count(int slot) {
		slot = refs[slot + 2] - 1;
		return slot < 0 ? (short)(slot + 2) : counts[slot];
	}

	@Override
	public void onBreak(BlockState newState, boolean moving) {
		cancelAssemble();
		for (ItemStack stack : inventory)
			ItemFluidUtil.dropStack(stack, level, worldPosition);
		for (ItemStack stack : disassembly)
			ItemFluidUtil.dropStack(stack, level, worldPosition);
	}

	/** @return the item handler exposed through {@link net.neoforged.neoforge.capabilities.Capabilities.ItemHandler#BLOCK} */
	public IItemHandler handler(Direction side) {
		switch(side) {
		case UP: return inv_top;
		case DOWN: return inv_out;
		default: return inv_main;
		}
	}


	private class InvOut implements IItemHandler {

		@Override
		public int getSlots() {
			return 22;
		}

		@Override
		public ItemStack getStackInSlot(int slot) {
			return Assembler.this.getStackInSlot(slot + 1);
		}

		@Override
		public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
			return stack;
		}

		@Override
		public ItemStack extractItem(int slot, int amount, boolean simulate) {
			if (slot == 0 && (amount = Math.min(amount, inventory[1].getCount() - 1)) <= 0)
				return ItemStack.EMPTY;
			return Assembler.this.extractItem(slot + 1, amount, simulate);
		}

		@Override
		public int getSlotLimit(int slot) {
			return Assembler.this.getSlotLimit(slot + 1);
		}

		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return false;
		}
	}


	private class InvMain implements IItemHandler {

		@Override
		public int getSlots() {
			return 22;
		}

		@Override
		public ItemStack getStackInSlot(int slot) {
			return Assembler.this.getStackInSlot(slot == 0 ? 0 : slot + 1);
		}

		@Override
		public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
			return Assembler.this.insertItem(slot == 0 ? 0 : slot + 1, stack, simulate);
		}

		@Override
		public ItemStack extractItem(int slot, int amount, boolean simulate) {
			return Assembler.this.extractItem(slot == 0 ? 0 : slot + 1, amount, simulate);
		}

		@Override
		public int getSlotLimit(int slot) {
			return Assembler.this.getSlotLimit(slot == 0 ? 0 : slot + 1);
		}

		@Override
		public boolean isItemValid(int slot, ItemStack stack) {
			return Assembler.this.isItemValid(slot == 0 ? 0 : slot + 1, stack);
		}
	}

}
