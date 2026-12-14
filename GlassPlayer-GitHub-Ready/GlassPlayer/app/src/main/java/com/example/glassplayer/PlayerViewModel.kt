package com.example.glassplayer

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun Track.toMediaItem() = MediaItem.Builder()
    .setMediaId(id.toString())
    .setUri(uri)
    .setMediaMetadata(
        MediaMetadata.Builder().setTitle(title).setArtist(artist).setArtworkUri(artUri).build()
    )
    .build()

class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private var controller: MediaController? = null
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    var tracks by mutableStateOf<List<Track>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    var isPlaying by mutableStateOf(false); private set
    var positionMs by mutableLongStateOf(0L); private set
    var durationMs by mutableLongStateOf(0L); private set
    var shuffle by mutableStateOf(false); private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    var liked by mutableStateOf(setOf<Long>()); private set
    var volume by mutableFloatStateOf(currentVolume()); private set

    val current: Track? get() = tracks.getOrNull(index)

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
        override fun onMediaItemTransition(item: MediaItem?, reason: Int) {
            controller?.let { index = it.currentMediaItemIndex.coerceAtLeast(0) }
            positionMs = 0
        }
        override fun onPlaybackStateChanged(state: Int) {
            val d = controller?.duration ?: return
            if (state == Player.STATE_READY && d > 0) durationMs = d
        }
    }

    init {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            try {
                controller = future.get().also { it.addListener(listener) }
                attach()
            } catch (_: Exception) { /* service unavailable */ }
        }, ContextCompat.getMainExecutor(app))

        viewModelScope.launch {
            while (isActive) {
                controller?.let { c ->
                    if (c.isPlaying) {
                        positionMs = c.currentPosition
                        if (c.duration > 0) durationMs = c.duration
                    }
                }
                delay(200)
            }
        }
    }

    fun loadTracks() {
        if (tracks.isNotEmpty()) return
        viewModelScope.launch {
            tracks = withContext(Dispatchers.IO) {
                MusicRepository.load(getApplication<Application>().contentResolver)
            }
            durationMs = tracks.firstOrNull()?.durationMs ?: 0
            attach()
        }
    }

    /** Runs once both the track list and the controller are ready; picks up a session that is already playing. */
    private fun attach() {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        val ids = tracks.map { it.id.toString() }
        val existing = List(c.mediaItemCount) { c.getMediaItemAt(it).mediaId }
        if (existing != ids) {
            c.setMediaItems(tracks.map { it.toMediaItem() })
            c.prepare()
        }
        index = c.currentMediaItemIndex.coerceIn(0, tracks.lastIndex)
        isPlaying = c.isPlaying
        positionMs = c.currentPosition
        durationMs = if (c.duration > 0) c.duration else tracks[index].durationMs
        shuffle = c.shuffleModeEnabled
        repeatMode = c.repeatMode
    }

    fun togglePlay() { controller?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun next() {
        controller?.let { if (it.hasNextMediaItem()) it.seekToNextMediaItem() else it.seekTo(0, 0) }
    }
    fun previous() {
        controller?.let { if (it.currentPosition > 3000) it.seekTo(0) else it.seekToPreviousMediaItem() }
    }
    fun playAt(i: Int) { controller?.let { it.seekTo(i, 0); it.play() } }

    fun seekToFraction(f: Float) {
        val d = durationMs.takeIf { it > 0 } ?: return
        val target = (d * f).toLong()
        controller?.seekTo(target); positionMs = target
    }

    fun toggleShuffle() { shuffle = !shuffle; controller?.shuffleModeEnabled = shuffle }
    fun cycleRepeat() {
        repeatMode = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        controller?.repeatMode = repeatMode
    }

    fun toggleLike() {
        val id = current?.id ?: return
        liked = if (id in liked) liked - id else liked + id
    }

    fun setVolume(f: Float) {
        volume = f
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, (f * max).toInt(), 0)
    }

    private fun currentVolume(): Float {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
    }

    override fun onCleared() {
        controller?.removeListener(listener)
        controller?.release()   // releases only our connection; the service keeps playing
    }
}
