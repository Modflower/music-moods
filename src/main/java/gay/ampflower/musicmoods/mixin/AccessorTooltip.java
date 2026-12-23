package gay.ampflower.musicmoods.mixin;

#if MC_1_21_6_OR_NEWER

import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

#if MC_26_4_OR_NEWER
import java.util.List;
#endif

/**
 * @author Ampflower
 * @since 0.7
 **/
@Mixin(Tooltip.class)
public interface AccessorTooltip {
	@Accessor
	#if MC_26_4_OR_NEWER
	List<Component> getMessages();
	#else
	Component getMessage();
	#endif
}

#endif
