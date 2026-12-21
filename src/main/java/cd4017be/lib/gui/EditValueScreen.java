package cd4017be.lib.gui;
import net.minecraft.client.gui.GuiGraphics;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.network.chat.CommonComponents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec.ValueSpec;


public class EditValueScreen<T> extends Screen {

	final Screen parent;
	final ConfigValue<T> value;
	final Class<T> type;
	final Component info;
	EditBox edit;

	@SuppressWarnings("unchecked")
	protected EditValueScreen(Screen parent, ValueSpec vspec, ConfigValue<T> value, String name) {
		super(Component.literal(name));
		this.parent = parent;
		this.value = value;
		this.type = (Class<T>)vspec.getClazz();
		String info = vspec.getComment();
		this.info = info == null ? null : Component.literal(info);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@SuppressWarnings("unchecked")
	public void setValue() {
		String s = edit.getValue();
		try {
			T val;
			if (type == Integer.class)
				val = (T)Integer.valueOf(s);
			else if (type == Long.class)
				val = (T)Long.valueOf(s);
			else if (type == Double.class)
				val = (T)Double.valueOf(s);
			else if (type == String.class)
				val = (T)s;
			else return; //TODO List & Enum
			value.set(val);
			onClose();
		} catch (NumberFormatException e) {
			edit.setValue(value.get().toString());
		}
	}

	@Override
	protected void init() {
		edit = addRenderableWidget(new EditBox(font, width / 2 - 108, height / 2, 216, 20, title));
		edit.setValue(value.get().toString());
		addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
			.bounds(width / 2 - 108, height / 2 + 40, 100, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> setValue())
			.bounds(width / 2 + 8, height / 2 + 40, 100, 20).build());
	}

	@Override
	public void render(GuiGraphics graphics, int mx, int my, float t) {
		renderBackground(graphics, mx, my, t);
		graphics.drawString(font, title, (width - font.width(title)) / 2, 10, -1);
		int x = width / 2 - 120, y = 30;
		for (FormattedCharSequence rop : font.split(info, 240))
			graphics.drawString(font, rop, x, y += font.lineHeight, 0xffc0c0c0);
		super.render(graphics, mx, my, t);
	}

}
