package cd4017be.lib.gui;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**Compatibility layer for the pre-1.20 static GUI helpers.
 * @author CD4017BE (ported) */
@OnlyIn(Dist.CLIENT)
public final class GuiUtils {

	private GuiUtils() {}

	public static void drawHoveringText(PoseStack pose, List<Component> text, int x, int y, int screenWidth, int screenHeight, int maxWidth, net.minecraft.client.gui.Font font) {
		GuiGraphics graphics = cd4017be.lib.util.GuiGraphicsCompat.of(pose);
		graphics.renderTooltip(font, text, java.util.Optional.empty(), x, y);
		cd4017be.lib.util.GuiGraphicsCompat.flush(graphics);
	}

	public static void drawHoveringText(PoseStack pose, ItemStack stack, int x, int y, int screenWidth, int screenHeight, net.minecraft.client.gui.Font font) {
		GuiGraphics graphics = cd4017be.lib.util.GuiGraphicsCompat.of(pose);
		graphics.renderTooltip(font, stack, x, y);
		cd4017be.lib.util.GuiGraphicsCompat.flush(graphics);
	}

	/**Draws a tinted fluid sprite quad (used by modular GUI fluid slots).*/
	public static void drawFluidQuad(PoseStack pose, net.minecraft.client.renderer.texture.TextureAtlasSprite sprite,
		float x, float y, float w, float h, int color) {
		com.mojang.blaze3d.vertex.BufferBuilder builder = new com.mojang.blaze3d.vertex.BufferBuilder(
			new com.mojang.blaze3d.vertex.ByteBufferBuilder(256),
			com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
			com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
		org.joml.Matrix4f mat = pose.last().pose();
		int r = color >> 16 & 0xff, g = color >> 8 & 0xff, b = color & 0xff, a = color >>> 24 & 0xff;
		builder.addVertex(mat, x, y + h, 0).setUv(sprite.getU0(), sprite.getV1()).setColor(r, g, b, a);
		builder.addVertex(mat, x + w, y + h, 0).setUv(sprite.getU1(), sprite.getV1()).setColor(r, g, b, a);
		builder.addVertex(mat, x + w, y, 0).setUv(sprite.getU1(), sprite.getV0()).setColor(r, g, b, a);
		builder.addVertex(mat, x, y, 0).setUv(sprite.getU0(), sprite.getV0()).setColor(r, g, b, a);
		com.mojang.blaze3d.systems.RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader);
		com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(builder.buildOrThrow());
	}

	/**Legacy textured-rect helper: the caller is responsible for binding the texture and shader. */
	public static void drawTexturedModalRect(PoseStack pose, int x, int y, int u, int v, int width, int height, float z) {
		com.mojang.blaze3d.vertex.BufferBuilder builder = new com.mojang.blaze3d.vertex.BufferBuilder(
			new com.mojang.blaze3d.vertex.ByteBufferBuilder(256 * 5 * 32),
			com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
			com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX);
		org.joml.Matrix4f mat = pose.last().pose();
		float u0 = u / 256F, v0 = v / 256F, u1 = (u + width) / 256F, v1 = (v + height) / 256F;
		builder.addVertex(mat, x, y + height, z).setUv(u0, v1);
		builder.addVertex(mat, x + width, y + height, z).setUv(u1, v1);
		builder.addVertex(mat, x + width, y, z).setUv(u1, v0);
		builder.addVertex(mat, x, y, z).setUv(u0, v0);
		com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(builder.buildOrThrow());
	}

	public static void drawTexturedModalRect(PoseStack pose, int x, int y, int u, int v, int width, int height, int z) {
		drawTexturedModalRect(pose, x, y, u, v, width, height, (float)z);
	}

	/**Legacy gradient rectangle helper (immediate-mode replacement).*/
	public static void drawGradientRect(org.joml.Matrix4f mat, int zLevel, int left, int top, int right, int bottom, int startColor, int endColor) {
		com.mojang.blaze3d.vertex.BufferBuilder builder = new com.mojang.blaze3d.vertex.BufferBuilder(
			new com.mojang.blaze3d.vertex.ByteBufferBuilder(128),
			com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS,
			com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR);
		float z = zLevel;
		int r0 = startColor >>> 16 & 0xff, g0 = startColor >>> 8 & 0xff, b0 = startColor & 0xff, a0 = startColor >>> 24 & 0xff;
		int r1 = endColor >>> 16 & 0xff, g1 = endColor >>> 8 & 0xff, b1 = endColor & 0xff, a1 = endColor >>> 24 & 0xff;
		builder.addVertex(mat, left, top, z).setColor(r0, g0, b0, a0);
		builder.addVertex(mat, left, bottom, z).setColor(r1, g1, b1, a1);
		builder.addVertex(mat, right, bottom, z).setColor(r1, g1, b1, a1);
		builder.addVertex(mat, right, top, z).setColor(r0, g0, b0, a0);
		com.mojang.blaze3d.systems.RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionColorShader);
		com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(builder.buildOrThrow());
	}

}

