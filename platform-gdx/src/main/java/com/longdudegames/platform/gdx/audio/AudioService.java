package com.longdudegames.platform.gdx.audio;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.longdudegames.platform.core.Service;
import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.event.Subscription;
import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.SettingChangedEvent;
import com.longdudegames.platform.core.settings.SettingsStore;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Bus-based audio service layered over libGDX {@link Sound} and {@link Music}.
 *
 * <p>Bus volume changes apply live to tracked {@link Music} streams and looping sounds; one-shot
 * sounds apply effective bus gain when started (libGDX {@link Sound} provides no playback-status
 * query for one-shots). Linear volumes in {@code [0, 1]} are mapped through a perceptual quadratic
 * curve ({@code v^2}).
 */
public final class AudioService implements Service {
  private final EnumMap<AudioBus, Float> busVolumes = new EnumMap<>(AudioBus.class);
  private final Map<Music, Float> trackedMusic = new LinkedHashMap<>();
  private final Map<LoopHandle, TrackedLoop> trackedLoops = new LinkedHashMap<>();

  private boolean muteWhenUnfocused = true;
  private boolean focused = true;
  private Subscription settingsSubscription;

  public AudioService() {
    for (AudioBus bus : AudioBus.values()) {
      busVolumes.put(bus, 0.8f);
    }
  }

  /** Binds this service to {@link SettingsStore} and live {@link SettingChangedEvent}s. */
  public void bindSettings(SettingsStore settings, EventBus eventBus) {
    Objects.requireNonNull(settings, "settings");
    syncFromSettings(settings);
    if (settingsSubscription != null) {
      settingsSubscription.unsubscribe();
    }
    if (eventBus != null) {
      settingsSubscription =
          eventBus.subscribe(
              SettingChangedEvent.class,
              event -> {
                switch (event.settingId()) {
                  case "audio.master" -> setBusVolume(AudioBus.MASTER, (Float) event.newValue());
                  case "audio.music" -> setBusVolume(AudioBus.MUSIC, (Float) event.newValue());
                  case "audio.sfx" -> setBusVolume(AudioBus.SFX, (Float) event.newValue());
                  case "audio.ui" -> setBusVolume(AudioBus.UI, (Float) event.newValue());
                  case "audio.mute_when_unfocused" ->
                      setMuteWhenUnfocused((Boolean) event.newValue());
                  default -> {}
                }
              });
    }
  }

  public void syncFromSettings(SettingsStore settings) {
    Objects.requireNonNull(settings, "settings");
    busVolumes.put(AudioBus.MASTER, clampLinear(settings.get(PlatformSettings.AUDIO_MASTER)));
    busVolumes.put(AudioBus.MUSIC, clampLinear(settings.get(PlatformSettings.AUDIO_MUSIC)));
    busVolumes.put(AudioBus.SFX, clampLinear(settings.get(PlatformSettings.AUDIO_SFX)));
    busVolumes.put(AudioBus.UI, clampLinear(settings.get(PlatformSettings.AUDIO_UI)));
    muteWhenUnfocused = settings.get(PlatformSettings.AUDIO_MUTE_UNFOCUSED);
    refreshAllVolumes();
  }

  public float busVolume(AudioBus bus) {
    Objects.requireNonNull(bus, "bus");
    return busVolumes.get(bus);
  }

  public void setBusVolume(AudioBus bus, float linearVolume) {
    Objects.requireNonNull(bus, "bus");
    busVolumes.put(bus, clampLinear(linearVolume));
    refreshAllVolumes();
  }

  public boolean isMuteWhenUnfocused() {
    return muteWhenUnfocused;
  }

  public void setMuteWhenUnfocused(boolean muteWhenUnfocused) {
    this.muteWhenUnfocused = muteWhenUnfocused;
    refreshAllVolumes();
  }

  public boolean isFocused() {
    return focused;
  }

  public void setFocused(boolean focused) {
    if (this.focused != focused) {
      this.focused = focused;
      refreshAllVolumes();
    }
  }

  /**
   * Computes perceptual gain {@code [0, 1]} for {@code bus}, accounting for master and focus mute.
   */
  public float effectiveGain(AudioBus bus) {
    Objects.requireNonNull(bus, "bus");
    if (!focused && muteWhenUnfocused) {
      return 0f;
    }
    float master = perceptual(busVolumes.get(AudioBus.MASTER));
    if (bus == AudioBus.MASTER) {
      return master;
    }
    return master * perceptual(busVolumes.get(bus));
  }

  public static float perceptual(float linear) {
    float c = clampLinear(linear);
    return c * c;
  }

  /** Plays a one-shot sound at the current effective gain of {@code bus}. */
  public long playOneShot(Sound sound, AudioBus bus) {
    return playOneShot(sound, bus, 1.0f, 1.0f, 0.0f);
  }

  public long playOneShot(Sound sound, AudioBus bus, float clipVolume, float pitch, float pan) {
    Objects.requireNonNull(sound, "sound");
    Objects.requireNonNull(bus, "bus");
    float gain = effectiveGain(bus) * clampLinear(clipVolume);
    return sound.play(gain, pitch, pan);
  }

  /** Starts a looping sound tracked for live bus-volume and focus-mute updates. */
  public LoopHandle playLoop(Sound sound, AudioBus bus, float clipVolume) {
    Objects.requireNonNull(sound, "sound");
    Objects.requireNonNull(bus, "bus");
    float clampedClip = clampLinear(clipVolume);
    long soundId = sound.loop(effectiveGain(bus) * clampedClip);
    LoopHandle handle = new LoopHandle(this, sound, soundId);
    trackedLoops.put(handle, new TrackedLoop(sound, soundId, bus, clampedClip));
    return handle;
  }

  public void trackMusic(Music music, float clipVolume) {
    Objects.requireNonNull(music, "music");
    float clamped = clampLinear(clipVolume);
    trackedMusic.put(music, clamped);
    music.setVolume(effectiveGain(AudioBus.MUSIC) * clamped);
  }

  public void updateMusicClipVolume(Music music, float clipVolume) {
    Objects.requireNonNull(music, "music");
    float clamped = clampLinear(clipVolume);
    if (trackedMusic.containsKey(music)) {
      trackedMusic.put(music, clamped);
    }
    music.setVolume(effectiveGain(AudioBus.MUSIC) * clamped);
  }

  public void untrackMusic(Music music) {
    Objects.requireNonNull(music, "music");
    trackedMusic.remove(music);
  }

  public void stopAllLoops() {
    Iterator<Map.Entry<LoopHandle, TrackedLoop>> it = trackedLoops.entrySet().iterator();
    while (it.hasNext()) {
      TrackedLoop loop = it.next().getValue();
      loop.sound().stop(loop.soundId());
      it.remove();
    }
  }

  void stopLoop(LoopHandle handle) {
    TrackedLoop removed = trackedLoops.remove(handle);
    if (removed != null) {
      removed.sound().stop(removed.soundId());
    }
  }

  private void refreshAllVolumes() {
    float musicGain = effectiveGain(AudioBus.MUSIC);
    for (Map.Entry<Music, Float> entry : trackedMusic.entrySet()) {
      entry.getKey().setVolume(musicGain * entry.getValue());
    }
    for (TrackedLoop loop : trackedLoops.values()) {
      loop.sound().setVolume(loop.soundId(), effectiveGain(loop.bus()) * loop.clipVolume());
    }
  }

  private static float clampLinear(float value) {
    if (!Float.isFinite(value)) {
      return 0f;
    }
    return Math.max(0f, Math.min(1f, value));
  }

  private record TrackedLoop(Sound sound, long soundId, AudioBus bus, float clipVolume) {}

  /** Handle to a tracked looping sound; call {@link #stop()} when finished. */
  public static final class LoopHandle {
    private final AudioService audioService;
    private final Sound sound;
    private final long soundId;
    private boolean stopped;

    LoopHandle(AudioService audioService, Sound sound, long soundId) {
      this.audioService = audioService;
      this.sound = sound;
      this.soundId = soundId;
    }

    public long soundId() {
      return soundId;
    }

    public boolean isStopped() {
      return stopped;
    }

    public void stop() {
      if (!stopped) {
        stopped = true;
        audioService.stopLoop(this);
      }
    }
  }
}
