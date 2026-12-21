package cd4017be.lib.templates;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;


/**
 * @author CD4017BE
 *
 */
public final class BaseSound {

	public final SoundEvent event;

	public BaseSound(ResourceLocation id) {
		this.event = SoundEvent.createVariableRangeEvent(id);
	}

	public static SoundEvent sound(ResourceLocation id) {
		return SoundEvent.createVariableRangeEvent(id);
	}

}
