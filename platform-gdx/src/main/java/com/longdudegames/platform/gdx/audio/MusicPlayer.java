package com.longdudegames.platform.gdx.audio;

import com.badlogic.gdx.audio.Music;
import com.longdudegames.platform.core.Service;
import java.util.List;
import java.util.Objects;

/**
 * Manages background music playback with smooth crossfading, looping, and playlists routed through
 * {@link AudioService}'s {@link AudioBus#MUSIC} bus.
 */
public final class MusicPlayer implements Service {
  private final AudioService audio;

  private Music current;
  private Music incoming;
  private float fadeDuration;
  private float fadeElapsed;

  private List<Music> playlist = List.of();
  private int playlistIndex = -1;
  private boolean playlistLoop = true;
  private float playlistCrossfadeSeconds = 0.5f;

  public MusicPlayer(AudioService audio) {
    this.audio = Objects.requireNonNull(audio, "audio");
  }

  public Music currentTrack() {
    return current;
  }

  public boolean isCrossfading() {
    return incoming != null;
  }

  /** Plays a single track immediately, stopping any active track or crossfade. */
  public void play(Music track, boolean looping) {
    Objects.requireNonNull(track, "track");
    clearPlaylist();
    stopInternal();
    current = track;
    current.setLooping(looping);
    audio.trackMusic(current, 1.0f);
    current.play();
  }

  /** Smoothly crossfades from the active track to {@code next} over {@code durationSeconds}. */
  public void crossfadeTo(Music next, float durationSeconds, boolean looping) {
    Objects.requireNonNull(next, "next");
    if (next == current && incoming == null) {
      current.setLooping(looping);
      return;
    }
    if (current == null || durationSeconds <= 0f) {
      play(next, looping);
      return;
    }
    if (incoming != null) {
      incoming.stop();
      audio.untrackMusic(incoming);
    }
    incoming = next;
    incoming.setLooping(looping);
    audio.trackMusic(incoming, 0.0f);
    incoming.play();
    fadeDuration = durationSeconds;
    fadeElapsed = 0f;
  }

  /** Starts a playlist that advances automatically when tracks finish playing. */
  public void setPlaylist(List<Music> tracks, boolean loop, float crossfadeSeconds) {
    Objects.requireNonNull(tracks, "tracks");
    stop();
    if (tracks.isEmpty()) {
      return;
    }
    this.playlist = List.copyOf(tracks);
    this.playlistLoop = loop;
    this.playlistCrossfadeSeconds = Math.max(0f, crossfadeSeconds);
    this.playlistIndex = 0;
    Music first = playlist.get(0);
    current = first;
    current.setLooping(playlist.size() == 1 && loop);
    audio.trackMusic(current, 1.0f);
    current.play();
  }

  /** Advances active crossfades and playlist progression; call once per frame. */
  public void update(float deltaSeconds) {
    if (deltaSeconds < 0f) {
      return;
    }
    if (incoming != null) {
      fadeElapsed += deltaSeconds;
      float t = Math.min(1.0f, fadeElapsed / fadeDuration);
      if (current != null) {
        audio.updateMusicClipVolume(current, 1.0f - t);
      }
      audio.updateMusicClipVolume(incoming, t);
      if (t >= 1.0f) {
        if (current != null) {
          current.stop();
          audio.untrackMusic(current);
        }
        current = incoming;
        incoming = null;
        fadeElapsed = 0f;
        fadeDuration = 0f;
      }
      return;
    }

    if (!playlist.isEmpty() && current != null && !current.isLooping() && !current.isPlaying()) {
      int nextIndex = playlistIndex + 1;
      if (nextIndex >= playlist.size()) {
        if (!playlistLoop) {
          return;
        }
        nextIndex = 0;
      }
      playlistIndex = nextIndex;
      Music nextTrack = playlist.get(playlistIndex);
      if (playlistCrossfadeSeconds > 0f) {
        crossfadeTo(nextTrack, playlistCrossfadeSeconds, false);
      } else {
        stopInternal();
        current = nextTrack;
        current.setLooping(false);
        audio.trackMusic(current, 1.0f);
        current.play();
      }
    }
  }

  public void stop() {
    clearPlaylist();
    stopInternal();
  }

  private void clearPlaylist() {
    playlist = List.of();
    playlistIndex = -1;
  }

  private void stopInternal() {
    if (incoming != null) {
      incoming.stop();
      audio.untrackMusic(incoming);
      incoming = null;
    }
    if (current != null) {
      current.stop();
      audio.untrackMusic(current);
      current = null;
    }
    fadeElapsed = 0f;
    fadeDuration = 0f;
  }
}
