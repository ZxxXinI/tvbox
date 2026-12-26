package com.tvbox.app.ui

import android.content.Context
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import com.tvbox.app.domain.ResolvedPlatformLiveStream
import com.tvbox.app.domain.VideoDecoderMode

internal class DirectFlvControl {
    var playback: DirectFlvPlayback? = null
    fun stop() {
        playback?.stop()
        playback = null
    }

    fun stopSurface(surface: Surface) {
        if (playback?.surface === surface) stop()
    }
}

@OptIn(UnstableApi::class)
@Composable
internal fun DirectFlvVideo(
    stream: ResolvedPlatformLiveStream,
    mode: VideoDecoderMode,
    control: DirectFlvControl,
    playingAllowed: Boolean,
    aspectRatio: Float,
    modifier: Modifier,
    onInterrupted: () -> Unit,
    onReport: (PlaybackInfo) -> Unit,
    onFallback: () -> Unit,
) {
    val context = LocalContext.current
    val currentInterrupt by rememberUpdatedState(onInterrupted)
    val currentReport by rememberUpdatedState(onReport)
    val currentFallback by rememberUpdatedState(onFallback)
    var surface by remember { mutableStateOf<Surface?>(null) }
    AndroidView(
        factory = { ctx ->
            AspectRatioFrameLayout(ctx).apply {
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                isFocusable = false
                addView(SurfaceView(ctx).apply {
                    isFocusable = false
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            surface = holder.surface
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            control.stopSurface(holder.surface)
                            surface = null
                        }
                    })
                }, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        },
        update = { it.setAspectRatio(aspectRatio) },
        modifier = modifier,
    )
    DisposableEffect(surface, stream, mode, playingAllowed) {
        val target = surface
        if (target == null || !target.isValid || !playingAllowed) {
            onDispose { }
        } else {
            val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            var disposed = false
            val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(directFlvAudioAttributes)
                .setWillPauseWhenDucked(true)
                .setOnAudioFocusChangeListener({ change ->
                    if (!disposed && change < 0) {
                        control.stop()
                        currentInterrupt()
                    }
                }, Handler(Looper.getMainLooper()))
                .build()
            if (audio.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                val playback = runCatching {
                    DirectFlvPlayback(stream.url, stream.headers, target, mode, { currentReport(it) }, { currentFallback() })
                }.getOrNull()
                if (playback == null) Handler(Looper.getMainLooper()).post { if (!disposed) currentFallback() }
                else {
                    control.playback = playback
                    playback.start()
                }
            } else {
                Handler(Looper.getMainLooper()).post { if (!disposed) currentInterrupt() }
            }
            onDispose {
                disposed = true
                control.stop()
                audio.abandonAudioFocusRequest(focus)
            }
        }
    }
}
