package cd4017be.lib.render.model;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import static cd4017be.lib.render.model.JitBakedModel.JIT_BAKED_MODEL;
import static cd4017be.lib.render.model.ScriptModel.resolveTex;

import java.util.*;
import net.minecraft.util.RandomSource;
import net.minecraft.client.renderer.RenderType;
import java.util.Map.Entry;
import java.util.function.Function;

import org.apache.commons.lang3.tuple.Pair;

import com.google.common.collect.Sets;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.data.*;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/**A Block Model that lets the TileEntity control what to render,
 * including custom BakedQuads via {@link JitBakedModel}
 * and/or part models via {@link PartModel}.
 * For convenience and to reduce file clutter, part models can
 * also be defined directly as {@link ScriptModel} via in-line code.<br>
 * 
 * JSON Format:<pre>
 * "parent": "parent/model",
 * "textures": {
 *     "particle": "texture:path",
 *     "script_tex_name": "texture:path",
 *     ...
 * },
 * "loader": "cd4017be_lib:te",
 * "parts": {
 *     "name1": "model:path",
 *     "name2": ["script", "code"],
 *     ...
 * }</pre>
 * @author CD4017BE */
@OnlyIn(Dist.CLIENT)
public class TileEntityModel implements IUnbakedGeometry<TileEntityModel> {

	private final List<Pair<String, IUnbakedGeometry<?>>> partModels;

	public TileEntityModel(List<Pair<String, IUnbakedGeometry<?>>> partModels) {
		this.partModels = partModels;
	}

	@Override
	public BakedModel bake(
		IGeometryBakingContext owner, ModelBaker bakery,
		Function<Material, TextureAtlasSprite> spriteGetter,
		ModelState modelTransform, ItemOverrides overrides
	) {
		HashMap<String, BakedModel> map = new HashMap<>(partModels.size());
		for (Pair<String, IUnbakedGeometry<?>> e : partModels)
			map.put(e.getLeft(), e.getRight().bake(
				owner, bakery, spriteGetter,
				modelTransform, overrides
			));
		return new Baked(
			map, owner.useBlockLight(), !owner.useAmbientOcclusion(), owner.useAmbientOcclusion(),
			spriteGetter.apply(owner.getMaterial("particle")), owner.getTransforms()
		);
	}

	@Override
	public void resolveParents(Function<ResourceLocation, UnbakedModel> modelGetter, IGeometryBakingContext owner) {
		for (Pair<String, IUnbakedGeometry<?>> e : partModels)
			e.getRight().resolveParents(modelGetter, owner);
	}


	@OnlyIn(Dist.CLIENT)
	public static class Baked implements IDynamicBakedModel {

		final Map<String, BakedModel> partMap;
		final TextureAtlasSprite particle;
		final ItemTransforms transforms;
		final boolean sideLit, gui3d, smoothLight;

		public Baked(
			Map<String, BakedModel> partMap, boolean sideLit, boolean gui3d,
			boolean smoothLight, TextureAtlasSprite particle,
			ItemTransforms transforms
		) {
			this.partMap = partMap;
			this.particle = particle;
			this.sideLit = sideLit;
			this.gui3d = gui3d;
			this.smoothLight = smoothLight;
			this.transforms = transforms;
		}

		@Override
		@SuppressWarnings("deprecation")
		public List<BakedQuad>
		getQuads(BlockState state, Direction side, RandomSource rand, ModelData data, RenderType renderType) {
			List<PartModel> parts = data.get(PartModel.PART_MODELS);
			BakedModel jitModel = data.get(JIT_BAKED_MODEL);
			if (parts == null)
				return jitModel == null ? Collections.emptyList()
					: jitModel.getQuads(state, side, rand, ModelData.EMPTY, null);
			ArrayList<BakedQuad> quads = new ArrayList<>();
			for (PartModel part : parts) {
				BakedModel m = partMap.get(part.name);
				if (m == null) continue;
				List<BakedQuad> list = m.getQuads(state, part.getSource(side), rand, data, renderType);
				if (!part.hasTransform())
					quads.addAll(list);
				else for (BakedQuad q : list)
					quads.add(part.transform(q));
			}
			if (jitModel != null)
				quads.addAll(jitModel.getQuads(state, side, rand));
			return quads;
		}

		@Override
		public ModelData getModelData(
			BlockAndTintGetter world, BlockPos pos, BlockState state, ModelData tileData
		) {
			BakedModel model = tileData.get(JIT_BAKED_MODEL);
			if (model != null)
				model.getModelData(world, pos, state, tileData);
			return tileData;
		}

		@Override
		public boolean isCustomRenderer() { return false; }

		@Override
		public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
			return getQuads(state, side, rand, ModelData.EMPTY, null);
		}

		@Override
		public boolean useAmbientOcclusion() {
			return smoothLight;
		}

		@Override
		public boolean isGui3d() {
			return gui3d;
		}

		@Override
		public boolean usesBlockLight() {
			return sideLit;
		}

		@Override
		public TextureAtlasSprite getParticleIcon() {
			return particle;
		}

		@Override
		@SuppressWarnings("deprecation")
		public TextureAtlasSprite getParticleIcon(ModelData data) {
			BakedModel model = data.get(JIT_BAKED_MODEL);
			if (model != null) {
				TextureAtlasSprite tex = model.getParticleIcon();
				if (tex != null) return tex;
			}
			return getParticleIcon();
		}

		@Override
		public ItemOverrides getOverrides() {
			return ModelDataItemOverride.INSTANCE;
		}

		@Override
		public ItemTransforms getTransforms() {
			return transforms;
		}

	}

	@OnlyIn(Dist.CLIENT)
	public static class Loader implements IGeometryLoader<TileEntityModel>, ResourceManagerReloadListener {

		public static final Loader INSTANCE = new Loader();

		private ArrayList<Runnable> invalidateCaches = new ArrayList<>();

		@Override
		public void onResourceManagerReload(ResourceManager resourceManager) {
			for (Runnable r : invalidateCaches) r.run();
		}

		@Override
		public TileEntityModel
		read(JsonObject modelContents, JsonDeserializationContext context) {
			List<Pair<String, IUnbakedGeometry<?>>> parts;
			if (modelContents.has("parts")) {
				JsonObject obj = modelContents.get("parts").getAsJsonObject();
				parts = new ArrayList<>(obj.size());
				for (Entry<String, JsonElement> e : obj.entrySet()) {
					IUnbakedGeometry<?> m;
					JsonElement v = e.getValue();
					if (v.isJsonArray())
						m = ScriptModel.Loader.INSTANCE.compileModel(
							new JsonArrayLineReader(v.getAsJsonArray()),
							e.getKey()
						);
					else m = new ModelRef(v.getAsString());
					parts.add(Pair.of(e.getKey(), m));
				}
			} else parts = Collections.emptyList();
			return new TileEntityModel(parts);
		}

	}

	/**@param cache a function to run when models reload */
	public static void registerCacheInvalidate(Runnable cache) {
		Loader.INSTANCE.invalidateCaches.add(cache);
	}

	public static final ModelData.Builder MODEL_DATA_BUILDER = ModelData.builder()
	.with(PartModel.PART_MODELS, null)
	.with(JIT_BAKED_MODEL, null);

}
