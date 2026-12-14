package com.example.glassplayer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import kotlin.random.Random

private val Ember = Color(0xFF7A2A0C)

@Composable
fun PlayerScreen(vm: PlayerViewModel) {
    val track = vm.current ?: return

    // Tint the background with a colour taken from the current album art
    val context = LocalContext.current
    var target by remember { mutableStateOf(Ember) }
    LaunchedEffect(track.id) {
        val req = ImageRequest.Builder(context)
            .data(track.artUri).allowHardware(false).size(96).build()
        val bmp = (context.imageLoader.execute(req) as? SuccessResult)?.drawable?.toBitmap()
        target = bmp?.let {
            val p = Palette.from(it).generate()
            (p.vibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch)?.let { sw -> Color(sw.rgb) }
        } ?: Ember
    }
    val glow by animateColorAsState(lerp(target, Color.Black, 0.2f), tween(800), label = "glow")

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(glow.copy(alpha = 0.6f), glow.copy(alpha = 0.12f).compositeOver(Color.Black), Color.Black),
                    center = Offset(700f, 300f), radius = 1600f
                )
            )
            .systemBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints {
            val wide = maxWidth > 640.dp
            GlassCard {
                if (wide) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Art(track, Modifier.size(220.dp))
                            Column(Modifier.weight(1f)) { Info(vm, track) }
                        }
                        UpNext(vm)
                    }
                } else {
                    Column(
                        Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Art(track, Modifier.fillMaxWidth().aspectRatio(1f))
                        Info(vm, track)
                        UpNext(vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(32.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
    ) { content() }
}

@Composable
private fun Art(track: Track, modifier: Modifier) {
    Crossfade(targetState = track, animationSpec = tween(600), label = "art", modifier = modifier) { t ->
        AsyncImage(
            model = t.artUri,
            contentDescription = t.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF2A1A14))
        )
    }
}

@Composable
private fun Info(vm: PlayerViewModel, track: Track) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Now playing · Late Drive", color = Color.White.copy(0.55f), fontSize = 12.sp, modifier = Modifier.weight(1f))
            val liked = track.id in vm.liked
            Icon(
                if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, "like",
                tint = if (liked) Color(0xFFFF6B4A) else Color.White.copy(0.8f),
                modifier = Modifier.size(22.dp).clickable { vm.toggleLike() }
            )
            Spacer(Modifier.width(14.dp))
            Icon(Icons.Filled.MoreHoriz, "more", tint = Color.White.copy(0.8f), modifier = Modifier.size(22.dp))
        }

        // title + artist
        AnimatedContent(
            targetState = track,
            transitionSpec = {
                (fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 3 }) togetherWith
                    (fadeOut(tween(250)) + slideOutVertically(tween(250)) { -it / 3 })
            },
            label = "title"
        ) { t ->
            Column {
                Text(t.title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist, color = Color.White.copy(0.55f), fontSize = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // waveform + times
        val progress = if (vm.durationMs > 0) vm.positionMs / vm.durationMs.toFloat() else 0f
        Waveform(track.id, progress, vm::seekToFraction, Modifier.fillMaxWidth().height(44.dp))
        Row {
            Text(fmt(vm.positionMs), color = Color.White.copy(0.55f), fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("-" + fmt((vm.durationMs - vm.positionMs).coerceAtLeast(0)), color = Color.White.copy(0.55f), fontSize = 12.sp)
        }

        Controls(vm)

        // volume
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.VolumeDown, null, tint = Color.White.copy(0.6f), modifier = Modifier.size(18.dp))
            Slider(
                value = vm.volume, onValueChange = vm::setVolume,
                modifier = Modifier.weight(1f).height(24.dp),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White, activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(0.25f)
                )
            )
            Icon(Icons.Filled.VolumeUp, null, tint = Color.White.copy(0.6f), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun Controls(vm: PlayerViewModel) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Shuffle, "shuffle",
            tint = if (vm.shuffle) Color.White else Color.White.copy(0.45f),
            modifier = Modifier.size(24.dp).clickable { vm.toggleShuffle() })
        Icon(Icons.Filled.SkipPrevious, "previous", tint = Color.White,
            modifier = Modifier.size(34.dp).clickable { vm.previous() })

        val press by animateFloatAsState(if (vm.isPlaying) 1f else 0.96f, label = "play")
        Box(
            Modifier.size(64.dp).scale(press).clip(CircleShape).background(Color.White)
                .clickable { vm.togglePlay() },
            contentAlignment = Alignment.Center
        ) {
            Icon(if (vm.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                "play/pause", tint = Color.Black, modifier = Modifier.size(34.dp))
        }

        Icon(Icons.Filled.SkipNext, "next", tint = Color.White,
            modifier = Modifier.size(34.dp).clickable { vm.next() })
        Icon(
            if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
            "repeat",
            tint = if (vm.repeatMode == Player.REPEAT_MODE_OFF) Color.White.copy(0.45f) else Color.White,
            modifier = Modifier.size(24.dp).clickable { vm.cycleRepeat() }
        )
    }
}

@Composable
private fun UpNext(vm: PlayerViewModel) {
    val totalMin = (vm.tracks.sumOf { it.durationMs } / 60000).toInt()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Text("Up next", color = Color.White.copy(0.55f), fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("${vm.tracks.size} tracks · $totalMin min", color = Color.White.copy(0.55f), fontSize = 12.sp)
        }
        val state = rememberLazyListState()
        LaunchedEffect(vm.index) { state.animateScrollToItem((vm.index - 2).coerceAtLeast(0)) }
        val pill = RoundedCornerShape(24.dp)
        LazyRow(
            state = state,
            modifier = Modifier.fillMaxWidth().clip(pill)
                .background(Color.White.copy(0.06f)).border(1.dp, Color.White.copy(0.1f), pill),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(vm.tracks, key = { _, t -> t.id }) { i, t ->
                val selected = i == vm.index
                val s by animateFloatAsState(if (selected) 1.15f else 1f, label = "thumb")
                AsyncImage(
                    model = t.artUri, contentDescription = t.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(46.dp).scale(s)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF2A1A14))
                        .then(if (selected) Modifier.border(1.5.dp, Color.White.copy(0.85f), RoundedCornerShape(12.dp)) else Modifier)
                        .clickable { vm.playAt(i) }
                )
            }
        }
    }
}

@Composable
private fun Waveform(seed: Long, progress: Float, onSeek: (Float) -> Unit, modifier: Modifier) {
    val bars = remember(seed) { Random(seed).let { r -> List(64) { 0.2f + r.nextFloat() * 0.8f } } }
    val seek by rememberUpdatedState(onSeek)
    Canvas(
        modifier
            .pointerInput(Unit) { detectTapGestures { seek((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ -> seek((change.position.x / size.width).coerceIn(0f, 1f)) }
            }
    ) {
        val n = bars.size
        val gap = 3.dp.toPx()
        val bw = (size.width - gap * (n - 1)) / n
        bars.forEachIndexed { i, h ->
            val bh = size.height * h
            drawRoundRect(
                color = if (i / n.toFloat() < progress) Color.White else Color.White.copy(0.28f),
                topLeft = Offset(i * (bw + gap), (size.height - bh) / 2),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(bw / 2)
            )
        }
    }
}

private fun fmt(ms: Long): String {
    val s = (ms / 1000).toInt()
    return "%d:%02d".format(s / 60, s % 60)
}
