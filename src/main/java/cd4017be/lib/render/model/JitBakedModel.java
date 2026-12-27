package cd4017be.lib.render.model;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

/**A model that is baked "just in time" by for example
 * a TileEntity to render special static graphics.
 * @see TileEntityModel
 * @author CD4017BE */
public class JitBakedModel implements IDynamicBakedModel {

	public static final ModelProperty<BakedModel> JIT_BAKED_MODEL = new ModelProperty<>();
	public static final int INNER = 6, AOC = 1, GUI3D = 2, LIT = 3;

	private final ModelData data;

	/** @return a fresh JIT model that will contribute to the given builder base. */
	public static JitBakedModel make(ModelData data) {
		return new JitBakedModel(0, data);
	}

	@SuppressWarnings("unchecked")
	public final ArrayList<BakedQuad>[] quads = new ArrayList[] {
		new ArrayList<BakedQuad>(), new ArrayList<BakedQuad>(),
		new ArrayList<BakedQuad>(), new ArrayList<BakedQuad>(),
		new ArrayList<BakedQuad>(), new ArrayList<BakedQuad>(),
		new ArrayList<BakedQuad>()
	};
	public TextureAtlasSprite particle;
	private final byte mode;

	public JitBakedModel(int mode) { this(mode, ModelData.EMPTY); }

	private JitBakedModel(int mode, ModelData data) {
		this.mode = (byte)mode;
		this.data = data;
	}

	/** @return the model data carrying this model after the quads have been filled. */
	public ModelData finish() {
		return data.derive().with(JIT_BAKED_MODEL, this).build();
	}

	public JitBakedModel clear() {
		for (ArrayList<?> q : quads) q.clear();
		return this;
	}

	public ArrayList<BakedQuad> inner() {
		return quads[INNER];
	}

	@Override
	public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand) {
		return quads[side == null ? INNER : side.ordinal()];
	}

	@Override
	public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource rand, ModelData extraData, RenderType renderType) {
		BakedModel override = extraData.get(JIT_BAKED_MODEL);
		if (override != null && override != this) return override.getQuads(state, side, rand, extraData, renderType);
		return getQuads(state, side, rand);
	}

	@Override
	public boolean useAmbientOcclusion() {
		return (mode & AOC) != 0;
	}

	@Override
	public boolean isGui3d() {
		return (mode & GUI3D) != 0;
	}

	@Override
	public boolean usesBlockLight() {
		return (mode & LIT) != 0;
	}

	@Override
	public TextureAtlasSprite getParticleIcon() {
		return particle;
	}

	@Override
	public boolean isCustomRenderer() {
		return false;
	}

	@Override
	public ItemOverrides getOverrides() {
		return ItemOverrides.EMPTY;
	}

	public void render(BufferBuilder vb, Pose mat, int light, int overlayColor) {
		for (ArrayList<BakedQuad> quads : this.quads)
			for (BakedQuad quad : quads)
				vb.putBulkData(mat, quad, 1, 1, 1, 1, light, overlayColor, true);
	}

	/**renders into the solid layer of a {@link MultiBufferSource}. */
	public void render(MultiBufferSource rtb, Pose mat, int light, int overlayColor) {
		VertexConsumer vb = rtb.getBuffer(RenderType.solid());
		for (ArrayList<BakedQuad> quads : this.quads)
			for (BakedQuad quad : quads)
				vb.putBulkData(mat, quad, 1, 1, 1, 1, light, overlayColor);
	}

}
