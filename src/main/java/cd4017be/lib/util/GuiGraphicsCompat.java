package cd4017be.lib.util;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

/**Creates a {@link GuiGraphics} around an existing pose stack for legacy GUI code.
 * @author CD4017BE (ported) */
@OnlyIn(Dist.CLIENT)
public final class GuiGraphicsCompat {

	private GuiGraphicsCompat() {}

	/**Creates a graphics helper and copies the current pose onto it.*/
	public static GuiGraphics of(PoseStack pose) {
		GuiGraphics graphics = new GuiGraphics(Minecraft.getInstance(),
			MultiBufferSource.immediate(new ByteBufferBuilder(8192)));
		graphics.pose().last().pose().set(pose.last().pose());
		graphics.pose().last().normal().set(pose.last().normal());
		return graphics;
	}

	/**Flushes queued vertices of a temporary graphics helper.*/
	public static void flush(GuiGraphics graphics) {
		graphics.flush();
	}

	/**Legacy {@code Font.draw(PoseStack, ...)} replacement that renders immediately.*/
	public static int drawString(Font font, String text, PoseStack pose, float x, float y, int color) {
		return drawString(font, text, pose, x, y, color, false);
	}

	public static int drawString(Font font, String text, PoseStack pose, float x, float y, int color, boolean shadow) {
		MultiBufferSource.BufferSource src = MultiBufferSource.immediate(new ByteBufferBuilder(4096));
		int w = font.drawInBatch(text, x, y, color, shadow, pose.last().pose(), src,
			Font.DisplayMode.NORMAL, 0, 15728880);
		src.endBatch();
		return w;
	}

	public static int drawString(Font font, Component text, PoseStack pose, float x, float y, int color) {
		MultiBufferSource.BufferSource src = MultiBufferSource.immediate(new ByteBufferBuilder(4096));
		int w = font.drawInBatch(text, x, y, color, false, pose.last().pose(), src,
			Font.DisplayMode.NORMAL, 0, 15728880);
		src.endBatch();
		return w;
	}

	public static int drawString(Font font, FormattedCharSequence text, PoseStack pose, float x, float y, int color) {
		MultiBufferSource.BufferSource src = MultiBufferSource.immediate(new ByteBufferBuilder(4096));
		int w = font.drawInBatch(text, x, y, color, false, pose.last().pose(), src,
			Font.DisplayMode.NORMAL, 0, 15728880);
		src.endBatch();
		return w;
	}

}
