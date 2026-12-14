package com.longdudegames.platform.gdx.audio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.longdudegames.platform.core.event.EventBus;
import com.longdudegames.platform.core.settings.PlatformSettings;
import com.longdudegames.platform.core.settings.SettingsStore;
import com.longdudegames.platform.testkit.TestPlatform;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AudioServiceTest {

  @Test
  void appliesPerceptualBusVolumesLiveToLoopsAndMusicAndMutesWhenUnfocused(@TempDir Path tempDir) {
    EventBus bus = new EventBus();
    SettingsStore settings =
        new SettingsStore(tempDir.resolve("settings.json"), TestPlatform.defaultClock(), bus);
    PlatformSettings.registerAll(settings);

    AudioService audio = new AudioService();
    audio.bindSettings(settings, bus);

    // Master 0.8 (0.64) * SFX 0.5 (0.25) = 0.16
    settings.set(PlatformSettings.AUDIO_SFX, 0.5f);
    assertThat(audio.effectiveGain(AudioBus.SFX)).isCloseTo(0.16f, within(0.001f));

    Sound oneShot = mock(Sound.class);
    audio.playOneShot(oneShot, AudioBus.SFX);
    verify(oneShot)
        .play(
            org.mockito.AdditionalMatchers.eq(0.16f, 0.001f),
            org.mockito.ArgumentMatchers.eq(1.0f),
            org.mockito.ArgumentMatchers.eq(0.0f));

    Sound loopSound = mock(Sound.class);
    when(loopSound.loop(anyFloat())).thenReturn(77L);
    AudioService.LoopHandle loop = audio.playLoop(loopSound, AudioBus.SFX, 1.0f);

    // Changing Master live updates tracked loop volume!
    settings.set(PlatformSettings.AUDIO_MASTER, 1.0f); // 1.0 * 0.25 = 0.25
    verify(loopSound).setVolume(77L, 0.25f);

    // Unfocusing mutes tracked loop when mute_when_unfocused is true.
    audio.setFocused(false);
    verify(loopSound).setVolume(77L, 0.0f);

    audio.setFocused(true);
    verify(loopSound, atLeastOnce()).setVolume(77L, 0.25f);

    loop.stop();
    verify(loopSound).stop(77L);
  }

  @Test
  void musicPlayerCrossfadesAndAdvancesPlaylist() {
    AudioService audio = new AudioService();
    audio.setBusVolume(AudioBus.MASTER, 1.0f);
    audio.setBusVolume(AudioBus.MUSIC, 1.0f);
    MusicPlayer player = new MusicPlayer(audio);

    Music trackA = mock(Music.class);
    Music trackB = mock(Music.class);

    player.play(trackA, true);
    verify(trackA).play();

    player.crossfadeTo(trackB, 1.0f, true);
    assertThat(player.isCrossfading()).isTrue();
    verify(trackB).play();

    player.update(0.5f);
    verify(trackA).setVolume(0.5f);
    verify(trackB).setVolume(0.5f);

    player.update(0.6f);
    assertThat(player.isCrossfading()).isFalse();
    assertThat(player.currentTrack()).isSameAs(trackB);
    verify(trackA).stop();

    // Playlist advance when current track stops playing.
    Music p1 = mock(Music.class);
    Music p2 = mock(Music.class);
    when(p1.isPlaying()).thenReturn(false);
    when(p1.isLooping()).thenReturn(false);

    player.setPlaylist(List.of(p1, p2), true, 0f);
    assertThat(player.currentTrack()).isSameAs(p1);

    player.update(0.016f);
    assertThat(player.currentTrack()).isSameAs(p2);
    verify(p2).play();
  }
}
