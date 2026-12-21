package cd4017be.lib.config;

import java.util.function.BiFunction;
import java.util.function.Supplier;

import cd4017be.lib.gui.ConfigGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig.Type;

/**Simplifies definition and registration of forge config files.<br>
 * In overriding constructor define config entries using {@link ModConfigSpec.Builder} and finally call {@link #finish()}.<br>
 * Later use {@link #register(String, Type)} for registration.
 * @author CD4017BE */
public class ModConfig implements Supplier<BiFunction<Minecraft, Screen, Screen>>{

	public final Type cfgType;
	public ModConfigSpec spec;

	protected ModConfig(Type type) {
		this.cfgType = type;
	}

	protected void finish(ModConfigSpec.Builder builder) {
		this.spec = builder.build();
	}

	public void register(String name) {
		ModLoadingContext.get().getActiveContainer().registerConfig(cfgType, spec,
			name + "-" + cfgType.name().toLowerCase() + ".toml");
	}

	@Override
	public BiFunction<Minecraft, Screen, Screen> get() {
		return spec.isLoaded() ? this::openGui : null;
	}

	@OnlyIn(Dist.CLIENT)
	public Screen openGui(Minecraft mc, Screen parent) {
		if (!spec.isLoaded()) return parent;
		return new ConfigGui(parent, Component.literal(cfgType.name()), spec);
	}

}
