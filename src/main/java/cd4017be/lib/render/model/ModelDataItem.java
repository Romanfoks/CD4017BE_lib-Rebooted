package cd4017be.lib.render.model;

import javax.annotation.Nullable;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;

public interface ModelDataItem {
	@OnlyIn(Dist.CLIENT)
	ModelData getModelData(ItemStack stack, @Nullable ClientLevel world, @Nullable LivingEntity livingEntity);
}