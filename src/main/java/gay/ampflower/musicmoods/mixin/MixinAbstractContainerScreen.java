/* Copyright 2025 Ampflower
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package gay.ampflower.musicmoods.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
#if MC_1_16_4_OR_OLDER
import org.lwjgl.glfw.GLFW;
#elif !MC_26_4_OR_NEWER
import com.mojang.blaze3d.platform.InputConstants;
#endif
import gay.ampflower.musicmoods.Config;
import gay.ampflower.musicmoods.client.MusicHandler;
import gay.ampflower.musicmoods.util.JukeboxUtil;
import net.minecraft.client.Minecraft;
#if MC_26_4_OR_NEWER
import net.minecraft.client.gui.components.inventory.SlotWidget;
#endif
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
#if MC_1_21_11_OR_OLDER
import net.minecraft.world.inventory.ClickType;
#else
#if !MC_26_2_OR_OLDER && !MC_26_4_OR_NEWER
import net.minecraft.client.input.MouseButtonEvent;
#endif
#if MC_26_4_OR_NEWER
import net.minecraft.world.inventory.AbstractContainerMenu;
#endif
import net.minecraft.world.inventory.ContainerInput;
#endif
#if !MC_26_4_OR_NEWER
import net.minecraft.world.inventory.Slot;
#else
import org.jspecify.annotations.Nullable;
#endif
import org.spongepowered.asm.mixin.Debug;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
#if !MC_26_4_OR_NEWER
import org.spongepowered.asm.mixin.injection.Slice;
#endif

/**
 * @author Ampflower
 * @since 0.6.12
 **/
@Debug(export = true)
@Mixin(AbstractContainerScreen.class)
public class MixinAbstractContainerScreen {
	@Unique
	private static final int RIGHT_MOUSE_BUTTON =
		#if MC_1_16_4_OR_OLDER
		GLFW.GLFW_MOUSE_BUTTON_RIGHT
		#elif MC_26_4_OR_NEWER
		AbstractContainerMenu.CONTAINER_CLICK_SECONDARY
		#else
		InputConstants.MOUSE_BUTTON_RIGHT
		#endif ;

	#if MC_26_3_OR_OLDER
	@WrapWithCondition(
		method = "mouseClicked",
		at = @At(
			value = "INVOKE",
			#if MC_1_21_11_OR_OLDER
			target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ClickType;)V",
			#elif MC_26_2_OR_OLDER
			target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V",
			#else
			target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;slotClicked(Lnet/minecraft/world/inventory/Slot;ILnet/minecraft/client/input/MouseButtonEvent;Lnet/minecraft/world/inventory/ContainerInput;)V",
			#endif
			ordinal = 0
		),
		slice = @Slice(from = @At(
			value = "FIELD",
			#if MC_1_21_11_OR_OLDER
			target = "Lnet/minecraft/world/inventory/ClickType;PICKUP:Lnet/minecraft/world/inventory/ClickType;"
			#else
			target = "Lnet/minecraft/world/inventory/ContainerInput;PICKUP:Lnet/minecraft/world/inventory/ContainerInput;"
			#endif
		))
	)
	private static boolean musicmoods$playDisc(
		final AbstractContainerScreen<?> self,
		final Slot slot,
		final int index,
		#if MC_26_2_OR_OLDER
		final int button,
		#else
		final MouseButtonEvent event,
		#endif
		#if MC_1_21_11_OR_OLDER
		final ClickType clickType
		#else
		final ContainerInput clickType
		#endif
	) {
	#else
	@WrapWithCondition(method = "tryPickUpItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V"))
	private static boolean musicmoods$playDisc(
		final AbstractContainerScreen<?> self,
		@Nullable SlotWidget slotWidget,
		final int slotId,
		final int button,
		ContainerInput clickType
	) {
		if (slotWidget == null) {
			return true;
		}
	#endif
		final var level = Minecraft.getInstance().level;

		#if !MC_26_2_OR_OLDER && MC_26_3_OR_OLDER
		final int button = event.button();
		#endif

		System.out.println("button : " + button);

		// General fast path
		if (level == null
			|| !Config.rightClickToPlay
			#if MC_1_21_11_OR_OLDER
			|| clickType != ClickType.PICKUP
			#else
			|| clickType != ContainerInput.PICKUP
			#endif
			|| button != RIGHT_MOUSE_BUTTON
			// Ensure we're one of either of these.
			// We don't really want to mess with normal inventory interactions.
			|| !isScreenPlayerInventory(self)
		) {
			return true;
		}

		#if MC_1_20_5_OR_OLDER
		final var optionalSong = JukeboxUtil.toStereoElseMono(slot.getItem());
		#elif MC_26_4_OR_NEWER
		final var optionalSong = JukeboxUtil.toStereoElseMono(level.registryAccess(), slotWidget.slot().getItem());
		#else
		final var optionalSong = JukeboxUtil.toStereoElseMono(level.registryAccess(), slot.getItem());
		#endif

		if (optionalSong.isEmpty()) {
			return true;
		}

		final var musicManager = Minecraft.getInstance().getMusicManager();
		final var musicHandler = (MusicHandler) musicManager;

		if (musicHandler.moods$isCurrentlyPlaying(optionalSong.get())) {
			musicManager.stopPlaying();
		} else {
			musicHandler.moods$intrudeJukeboxTrack(optionalSong.get());
		}

		return false;
	}

	@Unique
	private static boolean isScreenPlayerInventory(AbstractContainerScreen<?> screen) {
		return screen instanceof CreativeModeInventoryScreen
			|| screen instanceof InventoryScreen
			|| screen instanceof HorseInventoryScreen;
	}
}
