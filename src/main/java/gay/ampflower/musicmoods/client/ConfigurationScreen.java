/* Copyright 2023 Ampflower
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package gay.ampflower.musicmoods.client;// Created 2022-24-12T20:58:10

#if !OLD_FORGE && MC_1_16_4_OR_OLDER
import me.lambdaurora.spruceui.Position;
import me.lambdaurora.spruceui.SpruceTexts;
import me.lambdaurora.spruceui.option.SpruceCheckboxBooleanOption;
import me.lambdaurora.spruceui.option.SpruceCyclingOption;
import me.lambdaurora.spruceui.option.SpruceDoubleOption;
import me.lambdaurora.spruceui.option.SpruceFloatInputOption;
import me.lambdaurora.spruceui.option.SpruceIntegerInputOption;
import me.lambdaurora.spruceui.option.SpruceSeparatorOption;
import me.lambdaurora.spruceui.screen.SpruceScreen;
import me.lambdaurora.spruceui.widget.SpruceButtonWidget;
import me.lambdaurora.spruceui.widget.SpruceWidget;
import me.lambdaurora.spruceui.widget.container.SpruceOptionListWidget;
import me.lambdaurora.spruceui.widget.container.tabbed.SpruceTabbedWidget;
#elif MC_1_17 || !FORGE
import dev.lambdaurora.spruceui.Position;
import dev.lambdaurora.spruceui.SpruceTexts;
import dev.lambdaurora.spruceui.option.SpruceCheckboxBooleanOption;
import dev.lambdaurora.spruceui.option.SpruceCyclingOption;
import dev.lambdaurora.spruceui.option.SpruceDoubleOption;
import dev.lambdaurora.spruceui.option.SpruceFloatInputOption;
import dev.lambdaurora.spruceui.option.SpruceIntegerInputOption;
import dev.lambdaurora.spruceui.option.SpruceSeparatorOption;
import dev.lambdaurora.spruceui.screen.SpruceScreen;
import dev.lambdaurora.spruceui.widget.SpruceButtonWidget;
import dev.lambdaurora.spruceui.widget.SpruceWidget;
import dev.lambdaurora.spruceui.widget.container.SpruceOptionListWidget;
import dev.lambdaurora.spruceui.widget.container.tabbed.SpruceTabbedWidget;
#else
import org.thinkingstudio.obsidianui.Position;
import org.thinkingstudio.obsidianui.SpruceTexts;
import org.thinkingstudio.obsidianui.option.SpruceCheckboxBooleanOption;
import org.thinkingstudio.obsidianui.option.SpruceCyclingOption;
import org.thinkingstudio.obsidianui.option.SpruceDoubleOption;
import org.thinkingstudio.obsidianui.option.SpruceFloatInputOption;
import org.thinkingstudio.obsidianui.option.SpruceIntegerInputOption;
import org.thinkingstudio.obsidianui.option.SpruceSeparatorOption;
import org.thinkingstudio.obsidianui.screen.SpruceScreen;
import org.thinkingstudio.obsidianui.widget.SpruceButtonWidget;
import org.thinkingstudio.obsidianui.widget.SpruceWidget;
import org.thinkingstudio.obsidianui.widget.container.SpruceOptionListWidget;
import org.thinkingstudio.obsidianui.widget.container.tabbed.SpruceTabbedWidget;
#endif
import gay.ampflower.musicmoods.Config;
import gay.ampflower.musicmoods.Constants;
import gay.ampflower.musicmoods.Mint;
import gay.ampflower.musicmoods.config.OptionEnum;
import gay.ampflower.musicmoods.util.ModSupport;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.ErrorScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

#if MC_1_16_4_OR_OLDER
import org.apache.logging.log4j.Logger;
#else
import org.slf4j.Logger;
#endif

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

#if MC_1_18_OR_OLDER
import static gay.ampflower.musicmoods.Constants.literal;
import static gay.ampflower.musicmoods.Constants.translatable;
#else
import net.minecraft.client.OptionInstance;

import static net.minecraft.network.chat.Component.literal;
import static net.minecraft.network.chat.Component.translatable;
#endif

#if MC_1_21_6_OR_NEWER
import dev.lambdaurora.spruceui.tooltip.TooltipData;
import gay.ampflower.musicmoods.mixin.AccessorOptionInstance;
import gay.ampflower.musicmoods.mixin.AccessorTooltip;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.sounds.MusicManager;
#endif

#if MC_1_21_11_OR_NEWER
import net.minecraft.client.MusicToastDisplayState;
#endif

/**
 * @author Ampflower
 * @since 0.0.0
 **/
public class ConfigurationScreen extends SpruceScreen {
	private static final Logger logger = Constants.getLogger();
	private static final MethodHandles.Lookup SELF = MethodHandles.lookup();

	private static final Component AUDIO_DEVICE = translatable("options.audioDevice");
	private static final Component TICKER = translatable("music-moods.option.ticker");

	private final Screen parent;

	private SpruceTabbedWidget tabbedWidget;

	private boolean committed;

	public ConfigurationScreen(final Screen parent) {
		super(translatable("music-moods.gui.configuration"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		super.init();

		this.tabbedWidget = new SpruceTabbedWidget(
			Position.of(this, 0, 4),
			this.width,
			this.height - 35 - 4,
			this.title
		);

		addTabEntry("volume", this::buildVolumeList);
		addTabEntry("music", this::buildMusicOptionList);
		addTabEntry("jukebox", ConfigurationScreen::buildJukeboxOptionList);
		addTabEntry("demo", ConfigurationScreen::buildDemoList);
		if (!ModSupport.conflictsPresent.isEmpty) {
			addTabEntry("compatibility", ConfigurationScreen::buildCompatList);
		}
		addTabEntry("meta", ConfigurationScreen::buildMetaList);

		#if MC_1_16_4_OR_OLDER
		this.addWidget(this.tabbedWidget);

		this.addWidget(new SpruceButtonWidget(
			Position.of(this, this.width / 2 - (Constants.buttonWidth / 2), this.height - 28),
			Constants.buttonWidth, Constants.buttonHeight, SpruceTexts.GUI_DONE, btn -> onClose()
		));
		#else
		this.addRenderableWidget(this.tabbedWidget);

		this.addRenderableWidget(new SpruceButtonWidget(
			Position.of(this, this.width / 2 - (Constants.buttonWidth / 2), this.height - 28),
			Constants.buttonWidth, Constants.buttonHeight, SpruceTexts.GUI_DONE, btn -> onClose()
		));
		#endif
	}

	@Override
	public void removed() {
		if (!committed) {
			try {
				Config.commit();
				minecraft.options.save();
			} catch (IOException ioe) {
				logger.error("Failed to save Music Moods config. User not notified.", ioe);
			}
		}
	}

	@Override
	public void onClose() {
		try {
			committed = true;
			Config.commit();
			minecraft.options.save();
			Mint.setScreen(minecraft, parent);
		} catch (IOException ioe) {
			logger.error("Failed to save Music Moods config", ioe);
			Mint.setScreen(minecraft, new ErrorScreen(
				translatable("music-moods.gui.configuration.error"),
				literal(ioe.getLocalizedMessage())
			));
		}
	}

	protected void addTabEntry(String name, SpruceTabbedWidget.ContainerFactory factory) {
		final var key = "music-moods.gui.configuration." + name;
		this.tabbedWidget.addTabEntry(
			translatable(key),
			translatable(key + ".description").withStyle(ChatFormatting.GRAY),
			factory
		);
	}

	protected SpruceOptionListWidget buildVolumeList(int width, int height) {
		final var list = new SpruceOptionListWidget(Position.origin(), width, height);

		SoundSource last = null;

		for (final var value : SoundSource.values()) {
			if (value == SoundSource.MASTER) {
				list.addSingleOptionEntry(toSlider(value));
				continue;
			}

			if (last == null) {
				last = value;
				continue;
			}

			list.addOptionEntry(toSlider(last), toSlider(value));
			last = null;
		}

		if (last != null) {
			list.addSmallSingleOptionEntry(toSlider(last));
		}

		#if MC_1_18_OR_NEWER
		list.addSingleOptionEntry(soundDevices);
		#endif

		#if MC_1_18_OR_OLDER

		list.addSingleOptionEntry(new SpruceCheckboxBooleanOption(
			"options.showSubtitles",
			() -> minecraft.options.showSubtitles,
			value -> minecraft.options.showSubtitles = value,
			translation("options.showSubtitles.tooltip")
		));

		#else
		list.addOptionEntry(
			toCheckbox(
				"showSubtitles",
				minecraft.options.showSubtitles(),
				translatable("options.showSubtitles.tooltip")
			),
			toCheckbox(
				"directionalAudio",
				minecraft.options.directionalAudio(),
				translatable("options.directionalAudio.tooltip")
			)
		);
		#endif

		#if MC_1_21_6_OR_NEWER
		// Music tab primarily should house these, but it is here in vanilla's.
		list.addOptionEntry(
			musicFrequency,
			#if MC_1_21_11_OR_NEWER
			musicToast
			#else
			toCheckbox(
				"showNowPlayingToast",
				minecraft.options.showNowPlayingToast(),
				Component.translatable("options.showNowPlayingToast.tooltip")
			)
			#endif
		);
		#else
		try {
			list.addSingleOptionEntry(checkbox("alwaysPlayMusic"));
		} catch (ReflectiveOperationException roe) {
			throw new AssertionError("Unexpected access violation", roe);
		}
		#endif

		return list;
	}

	protected SpruceOptionListWidget buildMusicOptionList(int width, int height) {
		final var list = new SpruceOptionListWidget(Position.origin(), width, height);

		try {
			list.addSingleOptionEntry(separator("situationalMusic"));
			list.addSingleOptionEntry(cycling("situationalMusicReplacing"));
			#if MC_1_21_6_OR_NEWER
			list.addOptionEntry(checkbox("immediatelyPlayOnReplace"), musicFrequency);
			#else
			list.addOptionEntry(checkbox("immediatelyPlayOnReplace"), checkbox("alwaysPlayMusic"));
			#endif
			list.addSingleOptionEntry(separator("transitions"));
			list.addOptionEntry(intInput("fadeInTicks"), intInput("fadeOutTicks"));
			#if MC_1_21_6_OR_NEWER
			list.addSingleOptionEntry(checkbox("seamlessTransitions"));
			#else
			list.addOptionEntry(checkbox("seamlessTransitions"), checkbox("allowPausingMusic"));
			#endif
		} catch (ReflectiveOperationException roe) {
			throw new AssertionError("Unexpected access violation", roe);
		}

		return list;
	}

	protected static SpruceOptionListWidget buildJukeboxOptionList(int width, int height) {
		final var list = new SpruceOptionListWidget(Position.origin(), width, height);

		try {
			list.addSingleOptionEntry(separator("jukebox"));
			list.addOptionEntry(checkbox("jukeboxEnabled"), checkbox("jukeboxMultiplayer"));
			list.addSingleOptionEntry(separator("jukeboxRange"));
			list.addOptionEntry(floatSlider("jukeboxReplaceRange"), floatSlider("jukeboxFadeRange"));
			list.addSingleOptionEntry(separator("transitions"));
			list.addOptionEntry(intInput("jukeboxFadeMixTicks"), intInput("jukeboxFadeStopTicks"));
		} catch (ReflectiveOperationException roe) {
			throw new AssertionError("Unexpected access violation", roe);
		}

		return list;
	}

	protected static SpruceOptionListWidget buildDemoList(int width, int height) {
		final var list = new SpruceOptionListWidget(Position.origin(), width, height);

		try {
			list.addSingleOptionEntry(separator("modfest"));
			list.addSingleOptionEntry(checkbox("rightClickToPlay"));
		} catch (ReflectiveOperationException roe) {
			throw new AssertionError(roe);
		}

		return list;
	}

	protected static SpruceOptionListWidget buildCompatList(int width, int height) {
		final var list = new SpruceOptionListWidget(Position.origin(), width, height);

		try {
			if (ModSupport.tickersPresent.size() != 1) {
				list.addSingleOptionEntry(separator("compatibility"));
				list.addSingleOptionEntry(tickers);
			}

			if (ModSupport.timm) {
				list.addSingleOptionEntry(modSeparator("timm"));
				list.addOptionEntry(checkbox("timm$disableFade"), checkbox("timm$intrudeStructureMusic"));
			}
		} catch (Throwable roe) {
			throw new AssertionError("Unexpected access violation", roe);
		}

		return list;
	}

	protected static SpruceOptionListWidget buildMetaList(int width, int height) {
		final var list = new SpruceOptionListWidget(Position.origin(), width, height);

		try {
			list.addSingleOptionEntry(separator("modPack"));
			list.addSingleOptionEntry(checkbox("injectUiComponents", () -> ModSupport.isModMenuPresent));
		} catch (ReflectiveOperationException roe) {
			throw new AssertionError("Unexpected access violation", roe);
		}

		return list;
	}

	#if MC_1_19_OR_OLDER
	private SpruceDoubleOption toSlider(final SoundSource source) {
		final var key = "soundCategory." + source.name;
		return new SpruceDoubleOption(
			key,
			0,
			1,
			0.01F,
			() -> (double)minecraft.options.getSoundSourceVolume(source),
			value -> minecraft.options.setSoundCategoryVolume(source, value.floatValue()),
			self -> genericPercentage(key, self.get()),
			translation(key + ".description")
		);
	}
	#else
	private SpruceDoubleOption toSlider(final SoundSource source) {
		final var key = "soundCategory." + source.name;
		final var option = minecraft.options.getSoundSourceOptionInstance(source);
		return new SpruceDoubleOption(
			key,
			0,
			1,
			0.01F,
			option::get,
			option::set,
			self -> genericPercentage(key, self.get()),
			translation(key + ".description")
		);
	}
	#endif

	#if MC_1_19_OR_NEWER
	private static SpruceCheckboxBooleanOption toCheckbox(
		final String name,
		final OptionInstance<Boolean> option,
		final Component tooltip
	) {
		final var key = "options." + name;

		return new SpruceCheckboxBooleanOption(key, option::get, option::set, adapt(tooltip));
	}
	#endif

	private static MutableComponent tickerLang(final @Nullable String ticker) {
		if (ticker == null) {
			return translatable("music-moods.ticker.none");
		} else {
			return translatable("music-moods.ticker." + ticker);
		}
	}

	private static SpruceCyclingOption getTickers() {
		final var stepper = new DynamicStepper<String>(
			() -> ModSupport.tickersPresent,
			() -> Config.ticker,
			ticker -> Config.ticker = ticker,
			ticker -> genericValue(TICKER, tickerLang(ticker))
		);

		final var nl = literal("\n- ");
		final var tooltip = translatable("music-moods.option.ticker.description");

		for (final var ticker : ModSupport.tickersPresent) {
			tooltip.append(nl).append(tickerLang(ticker).withStyle(ChatFormatting.YELLOW));
		}

		return new SpruceCyclingOption(
			"music-moods.option.ticker",
			stepper,
			stepper,
			adapt(tooltip)
		);
	}

	#if MC_1_18_OR_NEWER
	private SpruceCyclingOption getSoundDevices() {
		final var key = "options.soundDevice";

		final Supplier<String> getter;
		final Consumer<String> setter;

		#if MC_1_18_OR_OLDER
		getter = () -> minecraft.options.soundDevice;
		setter = value -> minecraft.options.soundDevice = value;

		#else
		final var option = minecraft.options.soundDevice();

		getter = option::get;
		setter = option::set;
		#endif

		final var stepper = new DynamicStepper<String>(
			() -> {
				final var init = minecraft.soundManager.availableSoundDevices;
				final var list = new ArrayList<String>(init.size() + 1);
				list.add("");
				list.addAll(init);
				return list;
			},
			getter,
			setter,
			str -> {
				if ("".equals(str)) {
					return genericValue(AUDIO_DEVICE, "options.audioDevice.default");
				}

				if (str.startsWith(SoundEngine.OPEN_AL_SOFT_PREFIX)) {
					str = str.substring(SoundEngine.OPEN_AL_SOFT_PREFIX_LENGTH);
				}

				return genericValue(AUDIO_DEVICE, literal(str));
			}
		);

		final var nl = literal("\n- ");
		final var tooltip = translatable(key + ".tooltip");

		for (var device : minecraft.soundManager.availableSoundDevices) {
			if (device.startsWith(SoundEngine.OPEN_AL_SOFT_PREFIX)) {
				device = device.substring(SoundEngine.OPEN_AL_SOFT_PREFIX_LENGTH);
			}

			tooltip.append(nl).append(literal(device).withStyle(ChatFormatting.YELLOW));
		}

		return new SpruceCyclingOption(key, stepper, stepper, adapt(tooltip));
	}
	#endif

	#if MC_1_21_6_OR_NEWER
	private SpruceCyclingOption getMusicFrequency() {
		return enumOptionStepper(
			"options.music_frequency",
			Component.translatable("options.music_frequency.tooltip"),
			MusicManager.MusicFrequency.values(),
			minecraft.options.musicFrequency(),
			#if MC_1_21_11_OR_NEWER
			MusicManager.MusicFrequency::caption
			#else
			value -> Component.translatable(value.getKey())
			#endif
		);
	}
	#endif

	#if MC_1_21_11_OR_NEWER
	private SpruceCyclingOption getMusicToast() {
		return enumOptionStepper(
			"options.musicToast",
			Component.translatable("options.musicToast.tooltip"),
			MusicToastDisplayState.values(),
			minecraft.options.musicToast(),
			MusicToastDisplayState::text
		);
	}
	#endif

	#if MC_1_19_OR_NEWER
	private static <E extends Enum<E>> SpruceCyclingOption enumOptionStepper(
		final String key,
		final Component tooltip,
		final E[] enums,
		final OptionInstance<E> option,
		final Function<E, Component> caption
	) {
		final var translation = translatable(key);

		final var stepper = new EnumStepper<>(
			enums,
			option::get,
			option::set,
			value -> genericValue(translation, caption.apply(value))
		);

		return new SpruceCyclingOption(
			key,
			stepper,
			stepper,
			adapt(tooltip)
		);
	}
	#endif

	public static SpruceSeparatorOption modSeparator(String mod) {
		final var key = "music-moods.mod." + mod;
		return new SpruceSeparatorOption(key, true, translation(key + ".description"));
	}

	public static SpruceSeparatorOption separator(String field) {
		final var key = "music-moods.option.separator." + field;
		return new SpruceSeparatorOption(key, true, translation(key + ".description"));
	}

	public static SpruceFloatInputOption floatSlider(String field) throws IllegalAccessException, NoSuchFieldException {
		final var handle = SELF.findStaticVarHandle(Config.class, field, float.class);
		final var key = "music-moods.option." + field;
		return new SpruceFloatInputOption(
			key,
			() -> (float) handle.get(),
			handle::set,
			translation(key + ".description")
		);
	}

	public static SpruceIntegerInputOption intInput(String field) throws IllegalAccessException, NoSuchFieldException {
		final var handle = SELF.findStaticVarHandle(Config.class, field, int.class);
		final var key = "music-moods.option." + field;
		return new SpruceIntegerInputOption(
			key,
			() -> (int) handle.get(),
			handle::set,
			translation(key + ".description")
		);
	}

	public static SpruceCheckboxBooleanOption checkbox(String field)
		throws IllegalAccessException, NoSuchFieldException {
		final var handle = SELF.findStaticVarHandle(Config.class, field, boolean.class);
		final var key = "music-moods.option." + field;
		return new SpruceCheckboxBooleanOption(
			key,
			() -> (boolean) handle.get(),
			handle::set,
			translation(key + ".description")
		);
	}

	public static SpruceCheckboxBooleanOption checkbox(String field, BooleanSupplier isActive)
		throws IllegalAccessException, NoSuchFieldException {
		final var handle = SELF.findStaticVarHandle(Config.class, field, boolean.class);
		final var key = "music-moods.option." + field;
		return new SpruceCheckboxBooleanOption(
			key,
			() -> (boolean) handle.get(),
			handle::set,
			translation(key + ".description")
		) {
			@Override
			public SpruceWidget createWidget(final Position position, final int width) {
				final var widget = super.createWidget(position, width);
				widget.isActive = isActive.asBoolean;
				return widget;
			}
		};
	}

	public static SpruceCyclingOption cycling(String field) throws IllegalAccessException, NoSuchFieldException {
		final var handle = findEnumField(field);
		final var enums = (Enum<?>[]) handle.varType().getEnumConstants();
		final var key = "music-moods.option." + field;
		final var stepper = new EnumStepper(enums, handle, key);
		return new SpruceCyclingOption(key, stepper, stepper, translation(key + ".description"));
	}

	private static <T extends Enum<T>> SpruceCyclingOption cycling(
		final String key,
		final Class<T> supplier,
		final Supplier<T> getter,
		final Consumer<T> setter,
		final Function<T, Component> toName
	) {
		final var stepper = new EnumStepper<T>(supplier.getEnumConstants(), getter, setter, toName);

		return new SpruceCyclingOption(
			key,
			stepper,
			stepper,
			translation(key + ".description")
		);
	}

	private static <T> SpruceCyclingOption cycling(
		final String key,
		final Supplier<List<T>> supplier,
		final Supplier<T> getter,
		final Consumer<T> setter,
		final Function<T, Component> toName
	) {
		final var stepper = new DynamicStepper<T>(supplier, getter, setter, toName);
		return new SpruceCyclingOption(
			key,
			stepper,
			stepper,
			translation(key + ".description")
		);
	}

	private static VarHandle findEnumField(String name) throws IllegalAccessException, NoSuchFieldException {
		final var fields = Config.class.getFields();
		for (final var field : fields) {
			if (name.equals(field.getName())) {
				if (Enum.class.isAssignableFrom(field.getType())) {
					return SELF.unreflectVarHandle(field);
				}
				throw new NoSuchFieldException("Incompatible field " + field);
			}
		}
		throw new NoSuchFieldException("Cannot find " + name + " in Config");
	}

	private static Component genericValue(final String key, final String value) {
		return genericValue(translatable(key), translatable(value));
	}

	private static Component genericValue(final Component key, final String value) {
		return genericValue(key, translatable(value));
	}

	private static Component genericValue(final Component key, final Component value) {
		return translatable("options.generic_value", key, value);
	}

	private static Component genericPercentage(final String key, final double value) {
		return genericPercentage(translatable(key), (int) (value * 100.D));
	}

	private static Component genericPercentage(final Component key, final int value) {
		return translatable("options.percent_value", key, value);
	}

	#if MC_1_21_5_OR_OLDER
	private static Component translation(final String key) {
		return translatable(key);
	}
	private static Component adapt(final Component component) {
		return component;
	}
	#else
	private static TooltipData translation(final String key) {
		return adapt(Component.translatable(key));
	}

	private static TooltipData adapt(final Component component) {
		if (component == null || Component.empty().equals(component)) {
			return TooltipData.EMPTY;
		}
		return TooltipData.builder().text(component).build();
	}

	private static TooltipData adapt(final Tooltip tooltip) {
		if (tooltip == null) {
			return TooltipData.EMPTY;
		}
		#if MC_26_4_OR_NEWER
		var messages = ((AccessorTooltip) tooltip).messages;
		if (messages == null || messages.isEmpty) {
			return TooltipData.EMPTY;
		}
		if (messages.size() == 1) {
			return adapt(messages.getFirst());
		}
		var builder = TooltipData.builder();
		for (Component component : messages) {
			if (component == null) {
				continue;
			}
			builder.text(component);
		}
		return builder.build();
		#else
		return adapt(((AccessorTooltip) tooltip).message);
		#endif
	}

	private static <T> TooltipData adapt(final OptionInstance<T> instance) {
		return adapt(((AccessorOptionInstance<T>) (Object) instance).tooltip.apply(instance.get()));
	}
	#endif

	private record EnumStepper<T extends Enum<T>>(
		T[] enums,
		Supplier<T> getter,
		Consumer<T> setter,
		Function<T, Component> toName
	) implements Consumer<Integer>, Function<SpruceCyclingOption, Component> {

		private EnumStepper(final T[] enums, final VarHandle handle, final String key) {
			this(enums, () -> (T) handle.get(), handle::set, value -> {
				final var name = value.name().toLowerCase(Locale.ROOT);

				if (value instanceof OptionEnum option) {
					return translatable(
						key,
						translatable("music-moods.option.value." + option.localizationClass() + "." + name)
					);
				}

				return translatable(key, translatable("music-moods.option.value." + name));
			});
		}

		@Override
		public void accept(final Integer integer) {
			final int newIndex = (this.getter.get().ordinal() + integer) % this.enums.length;
			this.setter.accept(this.enums[newIndex]);
		}

		@Override
		public Component apply(final SpruceCyclingOption self) {
			return this.toName.apply(this.getter.get());
		}
	}

	private record DynamicStepper<T>(
		Supplier<List<T>> supplier,
		Supplier<T> getter,
		Consumer<T> setter,
		Function<T, Component> toName
	) implements Consumer<Integer>, Function<SpruceCyclingOption, Component> {

		@Override
		public void accept(final Integer integer) {
			final var list = this.supplier.get();
			final var curr = this.getter.get();
			final var index = list.indexOf(curr);
			final int newIndex = Mint.wrapPositive(index + integer, list.size());
			this.setter.accept(list.get(newIndex));
		}

		@Override
		public Component apply(final SpruceCyclingOption spruceCyclingOption) {
			return this.toName.apply(getter.get());
		}
	}
}
