package cd4017be.lib.item;

import cd4017be.lib.block.BlockTE;
import cd4017be.lib.render.model.ModelDataItem;
import cd4017be.lib.render.model.ModelDataItemOverride;
import cd4017be.lib.render.model.TileEntityModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;

/**Item that provides data from a stored BlockEntity to {@link TileEntityModel} for rendering.
 * @author CD4017BE */
public class TEModeledItem extends DocumentedBlockItem implements ModelDataItem {

	public TEModeledItem(BlockTE<?> id, Properties p) {
		super(id, p);
	}

	/**@param <T> return cast type
	 * @param stack
	 * @return new BlockEntity loaded from stack nbt */
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> T tileEntity(ItemStack stack) {
		BlockTE<T> block = (BlockTE<T>)getBlock();
		T te = block.tileType.create(BlockPos.ZERO, block.defaultBlockState());
		te.loadCustomOnly(stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag(),
			net.minecraft.core.RegistryAccess.EMPTY);
		return te;
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	public ModelData getModelData(
		ItemStack stack, ClientLevel world, LivingEntity entity
	) {
		CompoundTag nbt = stack.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
		if (nbt.isEmpty()) return ModelData.EMPTY;
		return ModelDataItemOverride.getCached(
			nbt.getInt("hash"), ()-> tileEntity(stack).getModelData()
		);
	}

}
