/* Copyright 2023 Ampflower
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package gay.ampflower.musicmoods.mixin;// Created 2022-24-12T20:34:50

import gay.ampflower.musicmoods.Config;
import gay.ampflower.musicmoods.Constants;
import gay.ampflower.musicmoods.Mint;
import gay.ampflower.musicmoods.client.MusicHandler;
import gay.ampflower.musicmoods.client.WeighedSoundEventsQuery;
import gay.ampflower.musicmoods.client.sound.MusicSoundInstance;
import gay.ampflower.musicmoods.client.sound.RecordSoundInstance;
import gay.ampflower.musicmoods.client.sound.Relativeable;
import gay.ampflower.musicmoods.compat.Marker;
import gay.ampflower.musicmoods.config.Replacing;
import gay.ampflower.musicmoods.debug.Debuggable;
import gay.ampflower.musicmoods.util.InternalSupport;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
#if MC_1_21_4_OR_NEWER && !MC_1_21_11_OR_NEWER
#define MUSIC_INFO
import net.minecraft.client.sounds.MusicInfo;
#endif
import net.minecraft.client.sounds.MusicManager;
#if MC_1_21_6_OR_NEWER
import net.minecraft.client.sounds.SoundEngine;
#endif
import net.minecraft.client.sounds.SoundManager;
#if MC_1_18_OR_NEWER
import net.minecraft.core.Holder;
#endif
import net.minecraft.network.chat.Component;
#if MC_1_21_11_OR_NEWER
import net.minecraft.resources.Identifier;
#else
import net.minecraft.resources.ResourceLocation;
#endif
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

#if MC_1_18_OR_OLDER
import java.util.Random;
#else
import net.minecraft.util.RandomSource;
#endif

#if MC_1_16_4_OR_OLDER
import org.apache.logging.log4j.Logger;
#else
import org.slf4j.Logger;
#endif

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * @author Ampflower
 * @since 0.0.0
 **/
@Mixin(value = MusicManager.class, priority = 500)
public abstract class MixinMusicManager implements MusicHandler, Debuggable {
	@Unique
	private static final Logger logger = Constants.getLogger("Music Moods: Music Manager");

	@Shadow
	@Nullable
	private SoundInstance currentMusic;

	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	private int nextSongDelay;
	@Shadow
	@Final
	#if MC_1_18_OR_OLDER
	private Random random;
	#else
	private RandomSource random;
	#endif

	#if MC_1_21_4_OR_NEWER
	@Shadow
	private float currentGain;

	@Shadow
	private boolean fadePlaying(final float volume) {
		throw new AssertionError();
	}
	#endif

	#if MC_1_21_6_OR_NEWER
	@Shadow
	private MusicManager.MusicFrequency gameMusicFrequency;
	@Shadow
	private boolean toastShown;

	@Shadow
	private String getCurrentMusicTranslationKey() {
		throw new AssertionError();
	}

	/**
	 * Records don't really bodge in well...
	 */
	@Unique
	private Component currentMusicName;
	#endif

	/**
	 * Whether the current track is interruptable.
	 */
	@Unique
	private boolean currentMusicIntruded;
	@Unique
	private SoundInstance focusedJukebox;
	@Unique
	private MusicSoundInstance fadingOutMusic;

	@Unique
	private final Set<#if (MC_1_21_11_OR_NEWER) Identifier #else ResourceLocation #endif > stereoTracks = new HashSet<>();
	@Unique
	private final Set<Map.Entry<Class<? extends SoundInstance>, #if (MC_1_21_11_OR_NEWER) Identifier #else ResourceLocation #endif >>
		waitWhatWhatAreYouDoing = new HashSet<>();

	@Unique
	private final Set<SoundInstance> intruding = new ReferenceOpenHashSet<>();
	@Unique
	private final Set<SoundInstance> potential = new ReferenceOpenHashSet<>();
	@Unique
	private long lastIntrusion;
	@Unique
	private long lastClear;

	#if MC_1_21_11_OR_NEWER
	@Unique
	private Identifier currentCompatibleLocation;
	#else
	@Unique
	private ResourceLocation currentCompatibleLocation;
	#endif

	@Unique
	private long totalTicks;
	@Unique
	private long completedTicks;
	@Unique
	private long lastTickTime;

	/**
	 * @author Ampflower
	 * @reason Better integration without having injects and redirects everywhere.
	 */
	@Overwrite
	public void tick() {
		// Debug tracker
		this.totalTicks++;
		this.lastTickTime = System.currentTimeMillis();

		final boolean hasIntrusion = this.tickIntrusions();

		if (Config.jukeboxEnabled
			&& (Config.jukeboxMultiplayer || !((AccessorMinecraft) minecraft).invokeIsMultiplayerServer())) {
			handleRecords(hasIntrusion);
		}

		final var musicInfo = this.minecraft.getSituationalMusic();
		//noinspection UnnecessaryLocalVariable - actually is used
		final var music = #if (MUSIC_INFO) musicInfo.music() #else musicInfo #endif ;
		final var soundManager = this.minecraft.getSoundManager();

		if (this.currentMusic != null) {
			#if MC_1_21_4_OR_NEWER
			final float volume = #if (MUSIC_INFO) musicInfo.volume() #else minecraft.musicVolume #endif;

			if (this.currentGain != volume) {
				// note: return intentionally not replicated.
				boolean playing = this.fadePlaying(volume);
				if (!playing) {
					this.stopMusic();
				}
			}
			#endif

			// Seamless Transitions requires this to be before the music == null check.
			if (!soundManager.isActive(this.currentMusic)) {
				this.clearCurrent();

				this.nextSongDelay = this.deriveNextSongDelay(music);
			}
			#if MC_1_21_6_OR_NEWER
			else if (!this.toastShown && this.currentMusic.getVolume() >= 0.75F) {
				Mint.toastManager(this.minecraft).showNowPlayingToast();
				this.toastShown = true;
			}
			#endif
		}

		var fadingOutMusic = this.fadingOutMusic;

		if (fadingOutMusic != null && !soundManager.isActive(fadingOutMusic)) {
			this.fadingOutMusic = fadingOutMusic = null;
		}

		// Vanilla behaviour.
		if (music == null) {
			this.handleMissingTrack();
			this.completedTicks++;
			return;
		}

		final var musicLocation = getLocation(music);

		// Allow the end user to say whether they want their music replaced at all.
		if (
			this.currentMusic != null
			&& !this.currentMusicIntruded
			&& (
				(
					Config.situationalMusicReplacing.replaces()
					&& (isLoudAndCompatible(fadingOutMusic, musicLocation) || shouldReplace(music))
				)
				|| hasIntrusion
			)
		) {
			this.fadeOrStopMusic(hasIntrusion ? Config.jukeboxFadeMixTicks : Config.fadeOutTicks);

			if (!hasIntrusion && isCompatible(fadingOutMusic, musicLocation)) {
				this.reset(0);
				this.currentMusic = fadingOutMusic;
				fadingOutMusic.setFadeIn(Config.fadeInTicks);
			} else if (!hasIntrusion && Config.immediatelyPlayOnReplace) {
				this.startPlayingFadeIn(musicInfo);
			} else {
				// Clear currentMusic, so it's not trying to tick it.
				this.clearCurrent();

				// Set the delay, since the old track is not applicable to move in.
				this.nextSongDelay = Mth.nextInt(this.random, 0, music.minDelay / 2);
			}
		}

		if (this.focusedJukebox != null) {
			if (soundManager.isActive(this.focusedJukebox)) {
				this.completedTicks++;
				return;
			}
			this.focusedJukebox = null;
		}

		if (
			!hasIntrusion
			&& (Config.chaoticallyPlayMusic || this.currentMusic == null)
			&& decrementSongDelay(music) <= 0
		) {
			if (fadingOutMusic != null) {
				this.startPlayingFadeIn(musicInfo);
			} else {
				this.startPlaying(musicInfo);
			}
		}

		this.completedTicks++;
	}

	@Unique
	private boolean tickIntrusions() {
		final var player = this.minecraft.player;
		if (player == null) {
			return false;
		}

		final SoundManager manager = this.minecraft.soundManager;

		boolean intrusion = false;
		boolean music = false;
		{
			final var itr = this.intruding.iterator();
			while (itr.hasNext()) {
				final SoundInstance instance = itr.next();
				if (!manager.isActive(instance)) {
					itr.remove();
					continue;
				}
				intrusion = true;
				music = true;
			}
		}
		{
			final float fadeSq = Mint.square(Config.jukeboxFadeRange);

			final var itr = this.potential.iterator();
			while (itr.hasNext()) {
				final SoundInstance instance = itr.next();
				if (!manager.isActive(instance)) {
					itr.remove();
					continue;
				}

				if (instance instanceof RecordSoundInstance) {
					// ignored for the purposes of this check.
					continue;
				}

				final double delta = Mint.squaredDistanceToCamera(instance);

				if (delta < fadeSq) {
					intrusion = true;
				}

				if (instance.source == SoundSource.MUSIC) {
					music = true;
				}
			}
		}

		if (intrusion) {
			if (
				!music
				&& System.currentTimeMillis() - this.lastClear < 5000
				&& System.currentTimeMillis() - this.lastIntrusion >= 5000
			) {
				return false;
			}

			if (this.focusedJukebox instanceof RecordSoundInstance lastFocused) {
				final var camera = Mint.camera(this.minecraft);

				final var cameraPos = Mint.cameraToPosition(camera);
				final var cameraRot = Mint.cameraToRotationVector(camera);

				lastFocused.centerOnOrigin(cameraPos, cameraRot);
			}

			this.lastIntrusion = System.currentTimeMillis();
			this.focusedJukebox = null;
			return true;
		} else {
			this.lastClear = System.currentTimeMillis();
			return System.currentTimeMillis() - this.lastIntrusion < 5000;
		}
	}

	@Unique
	private int deriveNextSongDelay(final Music music) {
		if (music == null) {
			return 100;
		}

		#if MC_1_21_6_OR_NEWER
		final var frequency = (AccessorMusicFrequency) (Object) this.gameMusicFrequency;
		if (frequency != null) {
			return Math.min(this.nextSongDelay, frequency.invokeGetNextSongDelay(music, this.random));
		}
		#endif

		// This shouldn't happen but IntelliJ is complaining.
		// Fall back to legacy logic in case this is actually true.

		final int minDelay;
		#if MC_1_21_5_OR_OLDER
		if (Config.alwaysPlayMusic) {
			minDelay = 100;
		} else
		#endif
		if (Config.chaoticallyPlayMusic) {
			// 10 seconds at 60 FPS
			minDelay = 600;
		} else {
			minDelay = music.minDelay;
		}

		return Math.min(this.nextSongDelay, Mth.nextInt(this.random, minDelay, music.maxDelay));
	}

	@Unique
	private void handleMissingTrack() {
		this.nextSongDelay = Math.max(this.nextSongDelay, 100);

		// Slightly deviant from vanilla behaviour; tho the biome may be requesting
		// silence.
		if (Config.situationalMusicReplacing == Replacing.always) {
			this.fadeOrStopMusic();
		}
	}

	@Unique
	private void handleRecords(final boolean hasIntrusion) {
		// Don't override intruded tracks.
		if (this.currentMusicIntruded || hasIntrusion) {
			return;
		}

		final var player = this.minecraft.player;
		if (player == null) {
			return;
		}

		final float fadeSq = Mint.square(Config.jukeboxFadeRange);
		final float replSq = Mint.square(Config.jukeboxReplaceRange);
		final float maxSq = Math.max(fadeSq, replSq);

		final var camera = Mint.camera(this.minecraft);

		final var cameraPos = Mint.cameraToPosition(camera);
		final var cameraRot = Mint.cameraToRotationVector(camera);

		if (maxSq <= 0) {
			if (this.focusedJukebox instanceof RecordSoundInstance lastFocused) {
				lastFocused.centerOnOrigin(cameraPos, cameraRot);
			}
			this.focusedJukebox = null;
			return;
		}

		#if MC_1_21_OR_OLDER
		final var levelEventHandler = this.minecraft.levelRenderer;
		#else
		final var levelEventHandler = ((AccessorClientLevel) this.minecraft.level).getLevelEventHandler();
		#endif

		final var map = ((AccessorLevelEventHandler) levelEventHandler).getPlayingJukeboxSongs();
		if (map.isEmpty() || map.size() > 128) {
			return;
		}

		final var soundManager = this.minecraft.getSoundManager();

		final var itr = map.entrySet().iterator();
		SoundInstance lastRecord = null;
		double lastDelta = Double.POSITIVE_INFINITY;
		while (itr.hasNext()) {
			final var entry = itr.next();

			if (!soundManager.isActive(entry.getValue())) {
				itr.remove();
				continue;
			}

			final double delta = Mint.squaredDistanceTo(entry.key, player);

			if (delta > maxSq) {
				continue;
			}

			// note: we'll favor RecordSoundInstance as we can mutate that to do our bidding.
			if (
				delta < lastDelta
				&& (entry.getValue() instanceof RecordSoundInstance || !(lastRecord instanceof RecordSoundInstance))
			) {
				lastRecord = entry.getValue();
				lastDelta = delta;
			}
		}

		if (this.focusedJukebox != lastRecord && this.focusedJukebox instanceof RecordSoundInstance lastFocused) {
			lastFocused.centerOnOrigin(cameraPos, cameraRot);
		}

		this.focusedJukebox = lastRecord;

		if (lastRecord == null) {
			return;
		}

		if (lastRecord instanceof RecordSoundInstance toFocus) {
			if (lastDelta > replSq) {
				toFocus.centerOnOrigin(cameraPos, cameraRot);
			} else {
				toFocus.centerOnPlayer(cameraPos, cameraRot);
			}
		}

		this.fadeOrStopMusic(Config.jukeboxFadeMixTicks);
	}

	#if MC_1_17_OR_OLDER
	@Override
	public boolean moods$intrudeJukeboxTrack(
		final @NotNull SoundEvent soundEvent,
		final @Nullable Component name
	) {
		if (
			this.currentMusicIntruded &&
			this.isCompatible(this.currentMusic, soundEvent.location)
		) {
			return false;
		}

		this.startPlayingIntruded(soundEvent, name);

		return true;
	}
	#else
	@Override
	public boolean moods$intrudeJukeboxTrack(
		final @NotNull Holder<SoundEvent> soundEvent,
		final @Nullable Component name
	) {
		if (
			this.currentMusicIntruded &&
			this.isCompatible(this.currentMusic, soundEvent.value().location)
		) {
			return false;
		}

		this.startPlayingIntruded(soundEvent, name);

		return true;
	}
	#endif

	#if MUSIC_INFO
	@Override
	public boolean moods$intrudeMusic(final @NotNull MusicInfo musicInfo) {
		if (
			this.currentMusicIntruded &&
			this.isCompatible(this.currentMusic, getLocation(musicInfo.music()))
		) {
			return false;
		}

		this.startPlayingIntruded(musicInfo);

		return true;
	}
	#else
	@Override
	public boolean moods$intrudeMusic(final @NotNull Music music) {
		if (
			this.currentMusicIntruded &&
			this.isCompatible(this.currentMusic, getLocation(music))
		) {
			return false;
		}

		this.startPlayingIntruded(music);

		return true;
	}
	#endif

	/**
	 * Determines whether to fall back to the previous track despite the situational
	 * music being set to not replace.
	 * <p>
	 * Used to negate 1 block biome switches from replacing the track when the
	 * biome's situational music doesn't replace. Note that the threshold is 75%
	 * volume before the old track is no longer applicable to be swapped back in.
	 *
	 * @param instance      The old instance currently being faded out.
	 * @param musicLocation The music location to test compatibility with.
	 * @return {@code true} if it is not null, loud and compatible, {@code false}
	 *         otherwise.
	 */
	@Unique
	private boolean isLoudAndCompatible(
		final MusicSoundInstance instance,
		final #if (MC_1_21_11_OR_NEWER) Identifier #else ResourceLocation #endif musicLocation
	) {
		if (instance == null || instance.getDirectVolume() < 0.75F) {
			return false;
		}

		return isCompatible(instance, musicLocation);
	}

	@Unique
	private boolean shouldReplace(final Music music) {
		return (Config.situationalMusicReplacing == Replacing.always || music.replaceCurrentMusic())
			   && this.isReplaceable(this.currentMusic, getLocation(music));
	}

	@Unique
	private boolean isReplaceable(
		final SoundInstance instance,
		final #if (MC_1_21_11_OR_NEWER) Identifier #else ResourceLocation #endif musicLocation
	) {
		return musicLocation != this.currentCompatibleLocation && !isCompatible(instance, musicLocation);
	}

	@Override
	public boolean moods$isCurrentlyPlaying(final SoundEvent soundEvent) {
		if (!this.currentMusicIntruded) {
			return false;
		}

		return isCompatible(this.currentMusic, soundEvent.location);
	}

	@Unique
	private boolean isCompatible(
		final SoundInstance instance,
		final #if (MC_1_21_11_OR_NEWER) Identifier #else ResourceLocation #endif musicLocation
	) {
		if (instance == null || musicLocation == null) {
			return false;
		}

		final var instLocation = #if (MC_1_21_11_OR_NEWER) instance.identifier #else instance.location #endif ;

		#if MC_26_4_OR_NEWER
		boolean soundExists = true;
		try {
			instance.getSound();
		} catch (NullPointerException e) {
			soundExists = false;
		}
		/*
		 This feels wrong; I don't like calling this in more than one place.
		 To avoid this, I've added the above check, and hopefully it will be sufficient.
		 - SkyNotTheLimit
		 */
		if (!soundExists && !instance.resolveAndSelectSound(minecraft.getSoundManager())) {
		#else
		final Sound sound = instance.getSound();
		if (sound == null) {
		#endif
			if (waitWhatWhatAreYouDoing.add(Map.entry(instance.getClass(), instLocation))) {
				logger.warn("Non-compliant sound instance! Returned null sound?");
				logger.warn("{} => {}, {}", instance, instance.getClass(), instLocation);
				logger.warn("Is someone racing with the music manager?");
			}
			return false;
		}

		#if MC_26_4_OR_NEWER
		final Sound sound = instance.getSound();
		#endif

		if (instLocation.equals(musicLocation)) {
			this.currentCompatibleLocation = musicLocation;
			return true;
		}

		final var weighedSounds = minecraft.getSoundManager().getSoundEvent(musicLocation);

		if (weighedSounds instanceof WeighedSoundEventsQuery query && query.contains(sound)) {
			this.currentCompatibleLocation = musicLocation;
			return true;
		}

		return false;
	}

	@Unique
	private int decrementSongDelay(Music music) {
		int maxDelay = music.maxDelay;
		#if MC_1_21_6_OR_NEWER
		final var frequency = (AccessorMusicFrequency) (Object) this.gameMusicFrequency;
		if (frequency != null) {
			maxDelay = Math.min(maxDelay, frequency.getMaxFrequency());
		}
		#else
		if (Config.alwaysPlayMusic) {
			maxDelay = 100;
		}
		#endif
		return this.nextSongDelay = Math.min(this.nextSongDelay - 1, maxDelay);
	}

	#if !MUSIC_INFO
	/**
	 * Reimplementation of {@link MusicManager#startPlaying(Music)} with a
	 * fade-in configured.
	 */
	@Unique
	private void startPlayingFadeIn(final Music music) {
		if (music == null) {
			return;
		}

		this.startPlayingCommon(#if MC_1_21_11_OR_NEWER music.sound #else music.event #endif ,
			null,
			1.f,
			Config.fadeInTicks
		);
	}
	#else

	/**
	 * Reimplementation of {@link MusicManager#startPlaying(MusicInfo)} with a
	 * fade-in configured.
	 */
	@Unique
	private void startPlayingFadeIn(final MusicInfo music) {
		if (music.music() == null || music.volume() <= 0) {
			return;
		}

		this.startPlayingCommon(music.music.event, null, music.volume(), Config.fadeInTicks);
	}
	#endif

	/**
	 * @author Ampflower
	 * @reason The original logic is proving itself ill-suited for Music Moods' needs
	 */
	#if !MUSIC_INFO
	@Overwrite
	public void startPlaying(final Music music) {
		if (music == null) {
			return;
		}

		if (Constants.walker.callerClass != MixinMusicManager.class) {
			this.reset(Config.jukeboxFadeMixTicks);
			this.currentMusicIntruded = true;
		}

		this.startPlayingCommon(#if MC_1_21_11_OR_NEWER music.sound #else music.event #endif , null, 1.f, 0);
	}
	#else
	@Overwrite
	public void startPlaying(final MusicInfo music) {
		if (music.music() == null || music.volume() <= 0) {
			return;
		}

		if (Constants.walker.callerClass != MixinMusicManager.class) {
			this.reset(Config.jukeboxFadeMixTicks);
			this.currentMusicIntruded = true;
		}

		this.startPlayingCommon(music.music.event, null, music.volume(), 0);
	}
	#endif

	@Unique
	private void startPlayingIntruded(
		final #if(MUSIC_INFO) MusicInfo #else Music #endif music
	) {
		this.reset(Config.jukeboxFadeMixTicks);

		this.currentMusicIntruded = true;
		this.startPlaying(music);
	}

	#if MC_1_17_OR_OLDER
	@Unique
	private void startPlayingIntruded(final SoundEvent soundEventHolder, final Component name) {
		this.reset(Config.jukeboxFadeMixTicks);

		this.currentMusicIntruded = true;
		this.startPlayingCommon(soundEventHolder, name, 1.f, 0);
	}
	#else
	@Unique
	private void startPlayingIntruded(final Holder<SoundEvent> soundEventHolder, final Component name) {
		this.reset(Config.jukeboxFadeMixTicks);

		this.currentMusicIntruded = true;
		this.startPlayingCommon(soundEventHolder, name, 1.f, 0);
	}

	@Unique
	private void startPlayingCommon(
		final Holder<SoundEvent> soundEvent,
		@SuppressWarnings("unused") final @Nullable Component name,
		@SuppressWarnings({"unused", "SameParameterValue"}) final float volume,
		final float fadeInTicks
	) {
		this.startPlayingCommon(soundEvent.value(), name, volume, fadeInTicks);
	}
	#endif

	@Marker("frozenLibTarget")
	@Unique
	private void startPlayingCommon(
		final SoundEvent soundEvent,
		@SuppressWarnings("unused") final @Nullable Component name,
		@SuppressWarnings({"unused", "SameParameterValue"}) final float volume,
		final float fadeInTicks
	) {
		this.currentMusic = new MusicSoundInstance(soundEvent, fadeInTicks);
		this.nextSongDelay = Integer.MAX_VALUE;
		#if MC_1_21_4_OR_NEWER
		this.currentGain = volume;
		#endif

		#if MC_26_4_OR_NEWER
		if (!this.currentMusic.resolveAndSelectSound(minecraft.getSoundManager())) {
		#else
		if (this.currentMusic.getSound() == SoundManager.EMPTY_SOUND) {
		#endif
			return;
		}

		#if MC_1_21_5_OR_OLDER
		this.minecraft.getSoundManager().play(this.currentMusic);
		#else
		final var state = this.minecraft.getSoundManager().play(this.currentMusic);
		if (state == SoundEngine.PlayResult.NOT_STARTED) {
			return;
		}

		this.updateCurrentMusicName(name);

		if (state == SoundEngine.PlayResult.STARTED || fadeInTicks <= 0) {
			Mint.toastManager(this.minecraft).showNowPlayingToast();
			this.toastShown = true;
		} else {
			this.toastShown = false;
		}
		#endif
	}

	@Unique
	private void reset(final int fadeOut) {
		if (this.focusedJukebox instanceof RecordSoundInstance lastFocused) {
			// Reset jukebox
			final var camera = Mint.camera(this.minecraft);

			final var cameraPos = Mint.cameraToPosition(camera);
			final var cameraRot = Mint.cameraToRotationVector(camera);

			lastFocused.centerOnOrigin(cameraPos, cameraRot);
		}
		this.focusedJukebox = null;

		this.fadeOrStopMusic(fadeOut);
	}

	@Unique
	private void fadeOrStopMusic() {
		this.fadeOrStopMusic(Config.fadeOutTicks);
	}

	@Unique
	private void fadeOrStopMusic(final float fadeOut) {
		// Do a fade out on the current music if configured to make it not jarring.
		if (fadeOut > 0 && this.currentMusic instanceof MusicSoundInstance music) {
			music.setFadeOut(fadeOut);
			this.fadingOutMusic = music;
			this.clearCurrent();
		} else {
			this.stopMusic();
		}
	}

	@Unique
	private void stopMusic() {
		this.minecraft.getSoundManager().stop(this.currentMusic);
		this.clearCurrent();
	}

	@Unique
	private void clearCurrent() {
		this.currentMusic = null;
		this.currentMusicIntruded = false;
		this.currentCompatibleLocation = null;

		#if MC_1_21_6_OR_NEWER
		this.currentMusicName = null;
		this.toastShown = false;
		Mint.toastManager(this.minecraft).hideNowPlayingToast();
		#endif
	}

	@Inject(method = {"stopPlaying()V"}, at = @At("RETURN"))
	private void clearOnStopPlaying(CallbackInfo ci) {
		this.clearCurrent();
	}

	@Override
	public void moods$removeProbableIntrusion(final SoundInstance instance) {
		if (!this.minecraft.isSameThread) {
			this.minecraft.execute(() -> this.removeProbableIntrusion(instance));
		} else {
			this.removeProbableIntrusion(instance);
		}
	}

	@Unique
	private void removeProbableIntrusion(final SoundInstance instance) {
		this.intruding.remove(instance);
		this.potential.remove(instance);
	}

	@Override
	public void moods$addProbableIntrusion(final SoundInstance instance, final boolean isGlobal) {
		if (!this.minecraft.isSameThread) {
			this.minecraft.execute(() -> this.addProbableIntrusion(instance, isGlobal));
		} else {
			this.addProbableIntrusion(instance, isGlobal);
		}
	}

	@Unique
	private void addProbableIntrusion(final SoundInstance instance, boolean isGlobal) {
		// Well, we don't really care if it's our track, do we?
		if (instance == this.currentMusic || instance == this.fadingOutMusic) {
			return;
		}

		final var resource = #if (MC_1_21_11_OR_NEWER) instance.identifier #else instance.location #endif ;

		// We can ignore UI here, as there's frankly no reason to count it.
		if (
			InternalSupport.ignoredSources.contains(instance.source)
			|| (instance.source == SoundSource.MASTER && resource.path.startsWith("ui."))
		) {
			return;
		}

		if (isGlobal && instance.getSource() != SoundSource.MUSIC && this.stereoTracks.add(resource)) {
			logger.warn(
				"{} ({}) is a stereo track on the {} sound source. Counting as an intruded unmanaged track.",
				instance,
				resource,
				instance.source
			);
		}

		if (!(instance instanceof Relativeable) && instance.isRelative()) {
			isGlobal = true;
		}

		if (isGlobal) {
			this.intruding.add(instance);
		} else {
			this.potential.add(instance);
		}
	}

	#if MC_1_21_6_OR_NEWER
	@Unique
	private void updateCurrentMusicName(final @Nullable Component name) {
		if (this.currentMusic == null) {
			this.currentMusicName = null;
			return;
		}

		if (name != null) {
			this.currentMusicName = name;
			return;
		}

		final String key = this.getCurrentMusicTranslationKey();

		if (key == null) {
			this.currentMusicName = null;
			return;
		}

		this.currentMusicName = Component.translatable(key.replace('/', '.'));
	}

	@Override
	public Component moods$getCurrentMusicName() {
		if (this.currentMusic == null) {
			return Component.empty();
		}

		if (this.currentMusicName == null) {
			updateCurrentMusicName(null);
		}

		return this.currentMusicName;
	}
	#endif

	/**
	 * Gets the identifier of the given music instance.
	 */
	@Unique
	#if MC_1_21_11_OR_NEWER
	private static Identifier getLocation(Music music) {
		return music.sound.value().location();
	}
	#else
	private static ResourceLocation getLocation(Music music) {
		#if MC_1_19_OR_OLDER
		return music.event.location;
		#else
		return music.event.value().location;
		#endif
	}
	#endif

	@Override
	public void moods$reload() {
		this.waitWhatWhatAreYouDoing.clear();
	}

	@Override
	public long moods$totalTicks() {
		return this.totalTicks;
	}

	@Override
	public long moods$completedTicks() {
		return this.completedTicks;
	}

	@Override
	public long moods$lastTickTime() {
		return this.lastTickTime;
	}
}
