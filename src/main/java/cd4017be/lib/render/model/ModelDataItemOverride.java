package cd4017be.lib.render.model;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.RandomSource;

import static cd4017be.lib.Lib.CFG_CLIENT;

import java.util.List;
import java.util.function.Supplier;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Direction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;

/**Allows feeding custom {@link ModelData} to a model for item rendering.
 * @author CD4017BE */
@OnlyIn(Dist.CLIENT)
public class ModelDataItemOverride extends ItemOverrides {

	public static final ModelDataItemOverride INSTANCE = new ModelDataItemOverride();
	private static final Int2ObjectLinkedOpenHashMap<ModelData> MODEL_CACHE
	= new Int2ObjectLinkedOpenHashMap<>();

	static {
		TileEntityModel.registerCacheInvalidate(MODEL_CACHE::clear);
	}

	/**@param hash identifier code of the model to look up
	 * @param generate function generating the model if not in cache
	 * @return cached (or generated) model data */
	public static ModelData getCached(int hash, Supplier<ModelData> generate) {
		ModelData data = MODEL_CACHE.getAndMoveToFirst(hash);
		if (data == null) {
			int max = CFG_CLIENT.itemModelCache.get();
			while (MODEL_CACHE.size() >= max) MODEL_CACHE.removeLast();
			MODEL_CACHE.putAndMoveToFirst(hash, data = generate.get());
		}
		return data;
	}

	@Override
	public BakedModel resolve(
		BakedModel model, ItemStack stack, ClientLevel world, LivingEntity livingEntity, int i
	) {
		Item item = stack.getItem();
		if (!(item instanceof ModelDataItem)) return model;
		ModelData data = ((ModelDataItem)item).getModelData(stack, world, livingEntity);
		if (data == ModelData.EMPTY) return model;
		return new BakedModelDataWrapper(model, data);
	}

	/**The vanilla item renderer still calls the 3-argument {@code getQuads} for every
	 * item. Without this wrapper those quads would bypass the dynamic model data. */
	public static class BakedModelDataWrapper implements BakedModel {

		protected final BakedModel parent;
		protected final ModelData data;

		public BakedModelDataWrapper(BakedModel parent, ModelData data) {
			this.parent = parent;
			this.data = data;
		}

		@Override
		public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
			List<BakedQuad> quads;
			if (side != null) {
				quads = parent.getQuads(state, side, rand, data, null);
			} else {
				quads = new java.util.ArrayList<>();
				for (Direction d : Direction.values())
					quads.addAll(parent.getQuads(state, d, rand, data, null));
				quads.addAll(parent.getQuads(state, null, rand, data, null));
			}
			return quads;
		}

		@Override
		public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData modelData, RenderType renderType) {
			return parent.getQuads(state, side, rand, data, renderType);
		}

		@Override
		public boolean useAmbientOcclusion() {
			return parent.useAmbientOcclusion();
		}

		@Override
		public boolean isGui3d() {
			return parent.isGui3d();
		}

		@Override
		public boolean usesBlockLight() {
			return parent.usesBlockLight();
		}

		@Override
		public boolean isCustomRenderer() {
			return parent.isCustomRenderer();
		}

		@Override
		public TextureAtlasSprite getParticleIcon() {
			return parent.getParticleIcon(data);
		}

		@Override
		public ItemOverrides getOverrides() {
			return parent.getOverrides();
		}

		@Override
		@SuppressWarnings("deprecation")
		public ItemTransforms getTransforms() {
			return parent.getTransforms();
		}

	}

}
