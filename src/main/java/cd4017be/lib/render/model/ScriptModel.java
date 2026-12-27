package cd4017be.lib.render.model;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

import java.io.*;
import java.util.*;
import java.util.function.Function;
import javax.script.ScriptException;

import com.google.gson.*;
import com.mojang.datafixers.util.Pair;

import cd4017be.lib.Lib;
import cd4017be.lib.render.model.ScriptModelBuilder.Quad;
import cd4017be.lib.script.ScriptLoader;
import cd4017be.lib.script.obj.IOperand;
import cd4017be.lib.script.obj.Nil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.SimpleBakedModel.Builder;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.ResourceLocation;
import com.mojang.math.Transformation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/**A model that generates its quads with script code.<br>
 * JSON Format:<pre>
 * "parent": "parent/model",
 * "textures": {
 *     "particle": "texture:path",
 *     "script_tex_name": "texture:path",
 *     ...
 * },
 * "loader": "cd4017be_lib:rcp",
 * "code": "script code"
 * "code": ["script", "code"]
 * </pre> The code will be run with <b>ARG</b> set to the
 * {@link ScriptModelBuilder} and <b>LOAD</b> set to a loader for
 * other scripts from .rcp files in <code>assets/model/</code>.
 * Scripts loaded with <code>LOAD:"namespace:script/path"</code>
 * will also have their <b>LOAD</b> variable set for loading more
 * scripts themselves.
 * @author CD4017BE */
@OnlyIn(Dist.CLIENT)
public class ScriptModel implements IUnbakedGeometry<ScriptModel> {

	private final Quad[] quads;

	public ScriptModel(List<Quad> list) {
		this.quads = list.toArray(new Quad[list.size()]);
	}

	@Override
	public BakedModel bake(
		IGeometryBakingContext owner, ModelBaker bakery,
		Function<Material, TextureAtlasSprite> spriteGetter,
		ModelState modelTransform, ItemOverrides overrides
	) {
		Transformation transf = modelTransform.getRotation();
		Function<String, TextureAtlasSprite> resolver
		= spriteGetter.compose(owner::getMaterial);
		
		Builder b = new Builder(
			owner.useAmbientOcclusion(), owner.useBlockLight(), owner.isGui3d(),
			owner.getTransforms(), overrides);
		for (Quad q : quads) q.bake(b, transf, resolver);
		return b.particle(resolver.apply("particle")).build();
	}

	@Override
	public void resolveParents(Function<ResourceLocation, UnbakedModel> modelGetter, IGeometryBakingContext owner) {
		// no explicit parent geometry: textures are resolved through the baking context
	}

	public static Material resolveTex(String name, IGeometryBakingContext owner, Set<com.mojang.datafixers.util.Pair<String, String>> missingTextureErrors) {
		return owner.getMaterial(name);
	}



	@OnlyIn(Dist.CLIENT)
	public static class Loader extends ScriptLoader implements IGeometryLoader<ScriptModel>, ResourceManagerReloadListener {

		public static final Loader INSTANCE = new Loader();
		private ResourceManager manager = Minecraft.getInstance().getResourceManager();
		private ScriptModelBuilder builder = new ScriptModelBuilder();

		@Override
		public synchronized void onResourceManagerReload(ResourceManager resourceManager) {
			manager = resourceManager;
			scripts.clear();
		}

		@Override
		public ScriptModel read(JsonObject modelContents, JsonDeserializationContext context) {
			JsonElement e = modelContents.get("code");
			if (e == null) throw new IllegalStateException("missing element 'code'");
			Reader r = e.isJsonArray()
				? new JsonArrayLineReader(e.getAsJsonArray())
				: new StringReader(e.getAsString());
			return compileModel(r, "code");
		}

		public synchronized ScriptModel compileModel(Reader r, String name) {
			try {
				return new ScriptModel(builder.run(compile(name, r)));
			} catch(ScriptException | IOException e) {
				throw new RuntimeException(e);
			}
		}

		@Override
		protected IOperand load(String name) {
			ResourceLocation rl = ResourceLocation.parse(name);
			rl = ResourceLocation.fromNamespaceAndPath(rl.getNamespace(), "models/" + rl.getPath() + ".rcp");
			java.util.Optional<Resource> resource = manager.getResource(rl);
			if (resource.isEmpty()) return Nil.NIL;
			try(java.io.InputStream in = resource.get().open()) {
				return compile(name, new InputStreamReader(in));
			} catch(IOException | ScriptException e) {
				Lib.LOG.error("Failed to load model script " + rl, e);
				return Nil.NIL;
			}
		}
	}

}
