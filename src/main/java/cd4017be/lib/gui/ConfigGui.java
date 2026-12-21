package cd4017be.lib.gui;

import com.electronwill.nightconfig.core.UnmodifiableConfig.Entry;
import com.electronwill.nightconfig.core.UnmodifiableConfig;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.*;

public class ConfigGui extends Screen {

	final Screen parent;
	final ModConfigSpec spec;
	final Object[] entries;

	public ConfigGui(Screen parent, Component title, ModConfigSpec spec) {
		this(parent, title, spec, spec.getValues());
	}

	public ConfigGui(
		Screen parent, Component title,
		ModConfigSpec spec, UnmodifiableConfig config
	) {
		super(title);
		this.parent = parent;
		this.spec = spec;
		this.entries = config.valueMap().entrySet().toArray();
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	@Override
	protected void init() {
		int i = 0, y = 40;
		for (int x = width / 2 - 208; i < entries.length - 1; i+=2, y+=25) {
			add(x, y, (Entry)entries[i]);
			add(x + 216, y, (Entry)entries[i+1]);
		}
		int x = width / 2 - 100;
		if (i < entries.length) add(x - 108, y, (Entry)entries[i]);
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
			.bounds(x, height - 27, 200, 20).build());
	}

	@Override
	public void render(GuiGraphics graphics, int mx, int my, float t) {
		renderBackground(graphics, mx, my, t);
		graphics.drawString(font, title, (width - font.width(title)) / 2, 10, -1);
		super.render(graphics, mx, my, t);
	}

	private void add(int x, int y, Entry e) {
		String key = e.getKey();
		Object obj = e.getValue();
		if (obj instanceof UnmodifiableConfig) {
			UnmodifiableConfig cfg = (UnmodifiableConfig)obj;
			Component title = Component.literal(key + " ->");
			addRenderableWidget(Button.builder(title,
				b -> minecraft.setScreen(new ConfigGui(this, title, spec, cfg)))
				.bounds(x, y, 200, 20).build());
			return;
		}
		if (!(obj instanceof ConfigValue)) return;
		ConfigValue<?> cv = (ConfigValue<?>)obj;
		ValueSpec vspec = spec.getSpec().get(cv.getPath());
		Style style = Style.EMPTY;
		if (vspec.restartType() == net.neoforged.neoforge.common.ModConfigSpec.RestartType.WORLD)
			style = style.withColor(TextColor.fromRgb(0xffff0000));
		Tooltip tooltip = null;
		if (vspec.getComment() != null)
			tooltip = Tooltip.create(Component.literal(vspec.getComment()));
		if (obj instanceof BooleanValue) {
			BooleanValue bv = (BooleanValue)obj;
			Component yes = Component.literal(key + " = true").setStyle(style);
			Component no = Component.literal(key + " = false").setStyle(style);
			Button btn = Button.builder(bv.get() ? yes : no, b -> {
				boolean state = !bv.get();
				bv.set(state);
				b.setMessage(state ? yes : no);
			}).bounds(x, y, 200, 20).build();
			if (tooltip != null) btn.setTooltip(tooltip);
			addRenderableWidget(btn);
			return;
		}
		Component title = Component.literal(
			font.plainSubstrByWidth(key + " = " + cv.get(), 198)
		).setStyle(style);
		Button btn = Button.builder(title,
			b -> minecraft.setScreen(new EditValueScreen<>(this, vspec, cv, key)))
			.bounds(x, y, 200, 20).build();
		if (tooltip != null) btn.setTooltip(tooltip);
		addRenderableWidget(btn);
	}

}
