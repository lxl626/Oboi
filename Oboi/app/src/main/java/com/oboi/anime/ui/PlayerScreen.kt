package com.oboi.anime.ui

import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.oboi.anime.data.AppStore
import com.oboi.anime.data.Danmaku
import com.oboi.anime.data.DanmakuApi
import com.oboi.anime.data.HistoryEntry
import com.oboi.anime.data.PlaybackData
import com.oboi.anime.data.Road
import com.oboi.anime.data.toJsonString
import com.oboi.anime.ui.theme.OboiColors
import com.oboi.anime.util.MediaUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

private enum class PlayerStage { Sniffing, Ready, Error }

private data class SniffResult(
    val url: String,
    val method: String,
    val body: String?,
    val pageUrl: String,
    val ua: String,
)

private data class ResolvedSource(
    val url: String,
    val isLocal: Boolean,
    val headers: Map<String, String>,
    val mime: String?,
    val variants: List<MediaUtil.QualityVariant>,
)

private val playlistClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
}

private val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@Composable
fun PlayerScreen(
    activity: ComponentActivity,
    initial: PlaybackData,
    contentRoot: ViewGroup,
) {
    val context: Context = activity
    val lifecycleOwner = LocalLifecycleOwner.current

    var roadIndex by remember { mutableIntStateOf(initial.roadIndex.coerceIn(0, (initial.roads.size - 1).coerceAtLeast(0))) }
    var episodeIndex by remember { mutableIntStateOf(initial.episodeIndex) }
    var stage by remember { mutableStateOf(PlayerStage.Sniffing) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    var sniffResult by remember { mutableStateOf<SniffResult?>(null) }
    var sniffPageUrl by remember { mutableStateOf("") }
    var resolved by remember { mutableStateOf<ResolvedSource?>(null) }
    var qualityIndex by remember { mutableIntStateOf(-1) }
    var qualityList by remember { mutableStateOf<List<MediaUtil.QualityVariant>>(emptyList()) }
    var buffering by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(initial.startPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var sliderPos by remember { mutableStateOf<Float?>(null) }
    var controlsVisible by remember { mutableStateOf(true) }
    var speed by remember { mutableFloatStateOf(AppStore.preferredSpeed.value) }
    var fullscreen by remember { mutableStateOf(true) }
    var showEpisodes by remember { mutableStateOf(false) }
    var showQuality by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var reachedEnd by remember { mutableStateOf(false) }
    var sheetRoadIndex by remember { mutableIntStateOf(roadIndex) }
    var hasPreparedOnce by remember { mutableStateOf(false) }
    var danmakuComments by remember { mutableStateOf<List<Danmaku>>(emptyList()) }
    var danmakuVisible by remember { mutableStateOf(true) }
    var danmakuLoading by remember { mutableStateOf(false) }
    var danmakuReload by remember { mutableIntStateOf(0) }
    var showCast by remember { mutableStateOf(false) }
    val danmakuEnabled by AppStore.danmakuEnabled.collectAsState()
    val dandanAppId by AppStore.dandanAppId.collectAsState()
    val dandanSecret by AppStore.dandanSecret.collectAsState()
    val inPip by PlayerActivity.pipMode.collectAsState()

    val currentRoad: Road? = initial.roads.getOrNull(roadIndex)
    val episodes = currentRoad?.episodes.orEmpty()
    val safeEpisodeIndex = episodeIndex.coerceIn(0, (episodes.size - 1).coerceAtLeast(0))
    val currentEpisode = episodes.getOrNull(safeEpisodeIndex)

    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .setTrackSelector(DefaultTrackSelector(context))
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    val sniffer = remember {
        VideoSniffer(
            context = context,
            attachParent = contentRoot,
            onSniffed = { url, method, body, pageUrl, ua ->
                sniffResult = SniffResult(url, method, body, pageUrl, ua)
            },
            onPageUrl = { sniffPageUrl = it },
        )
    }

    fun persistHistory(pos: Long, dur: Long) {
        val ep = currentEpisode ?: return
        if (pos <= 0 && dur <= 0) return
        AppStore.upsertHistory(
            HistoryEntry(
                subjectId = initial.subjectId,
                title = initial.title,
                cover = initial.cover,
                keyword = initial.keyword,
                ruleName = initial.ruleName,
                referer = initial.referer,
                userAgent = initial.userAgent,
                roadIndex = roadIndex,
                roadName = currentRoad?.name.orEmpty(),
                episodeIndex = safeEpisodeIndex,
                episodeName = ep.name,
                episodeUrl = ep.url,
                roadsJson = initial.roads.toJsonString(),
                positionMs = pos.coerceAtLeast(0),
                durationMs = dur.coerceAtLeast(0),
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    // 释放
    DisposableEffect(Unit) {
        onDispose {
            sniffer.stop()
            runCatching { exoPlayer.release() }
        }
    }

    // 生命周期：切后台暂停
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 全屏 / 横竖屏
    LaunchedEffect(fullscreen) {
        activity.requestedOrientation = if (fullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        if (fullscreen) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // 播放器监听
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    val d = exoPlayer.duration
                    if (d > 0) durationMs = d
                    if (exoPlayer.currentPosition > 0) positionMs = exoPlayer.currentPosition
                }
                if (state == Player.STATE_ENDED) {
                    controlsVisible = true
                    persistHistory(exoPlayer.duration, exoPlayer.duration)
                    reachedEnd = true
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                errorMsg = "播放失败：${error.errorCodeName}"
                stage = PlayerStage.Error
                controlsVisible = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // 进度刷新
    LaunchedEffect(exoPlayer) {
        while (isActive) {
            if (exoPlayer.isPlaying) {
                val d = exoPlayer.duration
                if (d > 0) durationMs = d
                positionMs = exoPlayer.currentPosition
            }
            delay(500)
        }
    }

    // 定时保存历史
    LaunchedEffect(exoPlayer, roadIndex, safeEpisodeIndex) {
        if (currentEpisode == null) return@LaunchedEffect
        while (isActive) {
            delay(4000)
            if (exoPlayer.isPlaying) {
                persistHistory(exoPlayer.currentPosition, exoPlayer.duration)
            }
        }
    }

    // 切换剧集时保存并清理
    DisposableEffect(roadIndex, safeEpisodeIndex) {
        onDispose {
            val pos = runCatching { exoPlayer.currentPosition }.getOrDefault(0L)
            val dur = runCatching { exoPlayer.duration }.getOrDefault(0L)
            persistHistory(if (pos > 0) pos else positionMs, if (dur > 0) dur else durationMs)
        }
    }

    // 倍速
    LaunchedEffect(speed) {
        exoPlayer.setPlaybackSpeed(speed)
    }

    // 弹幕加载（弹弹play 开放平台，需要用户自备 AppId/AppSecret）
    LaunchedEffect(roadIndex, safeEpisodeIndex, danmakuEnabled, dandanAppId, dandanSecret, danmakuReload) {
        danmakuComments = emptyList()
        val ep = currentEpisode ?: return@LaunchedEffect
        if (!danmakuEnabled || dandanAppId.isBlank() || dandanSecret.isBlank()) return@LaunchedEffect
        danmakuLoading = true
        try {
            val epNumber = DanmakuApi.parseEpisodeNumber(ep.name, safeEpisodeIndex)
            val episodeId = DanmakuApi.findEpisodeId(initial.subjectId, initial.title, epNumber)
            if (episodeId != null) {
                danmakuComments = DanmakuApi.fetchComments(episodeId)
            }
        } catch (_: Exception) {
        }
        danmakuLoading = false
    }

    // 开始解析一集
    LaunchedEffect(roadIndex, episodeIndex, retryKey) {
        val ep = currentEpisode ?: return@LaunchedEffect
        sniffResult = null
        sniffPageUrl = ""
        resolved = null
        qualityList = emptyList()
        qualityIndex = -1
        errorMsg = null
        buffering = true
        controlsVisible = true
        stage = PlayerStage.Sniffing
        exoPlayer.stop()
        if (MediaUtil.isDirectMedia(ep.url)) {
            sniffResult = SniffResult(ep.url, "GET", null, ep.url, initial.userAgent)
        } else {
            sniffer.start(ep.url, initial.userAgent.ifBlank { null }, initial.referer.ifBlank { null })
        }
    }

    // 嗅探超时
    LaunchedEffect(stage, episodeIndex, roadIndex, retryKey) {
        if (stage == PlayerStage.Sniffing && !MediaUtil.isDirectMedia(currentEpisode?.url.orEmpty())) {
            delay(30000)
            if (stage == PlayerStage.Sniffing) {
                sniffer.stop()
                stage = PlayerStage.Error
                errorMsg = "未嗅探到视频源，可重试或切换其他线路/来源"
                controlsVisible = true
            }
        }
    }

    // 嗅探到地址后解析并播放
    LaunchedEffect(sniffResult) {
        val sniffed = sniffResult ?: return@LaunchedEffect
        val ep = currentEpisode ?: return@LaunchedEffect
        val referer = listOf(sniffed.pageUrl, sniffPageUrl, initial.referer)
            .firstOrNull { it.isNotBlank() } ?: ""
        val headers = LinkedHashMap<String, String>()
        if (referer.isNotBlank()) headers["Referer"] = referer
        headers["User-Agent"] = sniffed.ua.ifBlank { initial.userAgent.ifBlank { DEFAULT_UA } }
        val startPos = if (roadIndex == initial.roadIndex && safeEpisodeIndex == initial.episodeIndex && !hasPreparedOnce) {
            initial.startPositionMs
        } else 0L
        try {
            val source = prepareSource(
                rawUrl = sniffed.url,
                method = sniffed.method,
                body = sniffed.body,
                headers = headers,
                cacheDir = File(context.cacheDir, "playlists").apply { mkdirs() },
            )
            resolved = source
            qualityList = source.variants
            qualityIndex = -1
            stage = PlayerStage.Ready
            hasPreparedOnce = true
            playResolved(exoPlayer, context, source, -1, startPos)
            positionMs = startPos
        } catch (e: Exception) {
            errorMsg = "解析视频源失败：${e.message ?: "未知错误"}"
            stage = PlayerStage.Error
            controlsVisible = true
        }
    }

    // 控制栏自动隐藏
    LaunchedEffect(controlsVisible, playing, showEpisodes, showQuality, showSpeed) {
        if (controlsVisible && !showEpisodes && !showQuality && !showSpeed) {
            delay(4500)
            controlsVisible = false
        }
    }

    fun applyQuality(index: Int) {
        val source = resolved ?: return
        val pos = exoPlayer.currentPosition
        qualityIndex = index
        showQuality = false
        controlsVisible = true
        playResolved(exoPlayer, context, source, index, pos)
    }

    fun switchEpisode(newRoad: Int, newEpisode: Int) {
        showEpisodes = false
        if (newRoad == roadIndex && newEpisode == safeEpisodeIndex) return
        if (newRoad != roadIndex) {
            roadIndex = newRoad
            episodeIndex = 0
        }
        episodeIndex = newEpisode
    }

    fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                activity.enterPictureInPictureMode(params)
            }
        }
    }

    // 自动连播下一集
    LaunchedEffect(reachedEnd) {
        if (reachedEnd) {
            reachedEnd = false
            if (AppStore.autoNext.value && safeEpisodeIndex < episodes.size - 1) {
                switchEpisode(roadIndex, safeEpisodeIndex + 1)
            }
        }
    }

    BackHandler(enabled = fullscreen) {
        fullscreen = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    keepScreenOn = true
                    player = exoPlayer
                }
            },
            update = { view -> view.player = exoPlayer },
            modifier = Modifier.fillMaxSize(),
        )

        // 点击切换控制栏
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (stage == PlayerStage.Ready) controlsVisible = !controlsVisible
                }
        )

        // 弹幕层
        if (danmakuEnabled && danmakuVisible && danmakuComments.isNotEmpty()) {
            DanmakuOverlay(
                comments = danmakuComments,
                visible = danmakuVisible && stage == PlayerStage.Ready,
                positionProvider = { exoPlayer.currentPosition },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 缓冲中
        if (!inPip && stage == PlayerStage.Ready && buffering) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp),
            )
        }

        // 解析中 / 错误
        if (!inPip && stage == PlayerStage.Sniffing) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = OboiColors.Orange, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                Spacer(Modifier.height(12.dp))
                Text("正在解析视频源…", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }
        if (!inPip && stage == PlayerStage.Error) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = errorMsg ?: "播放失败",
                    color = Color.White,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DialogActionButton("重试") {
                        errorMsg = null
                        retryKey++
                    }
                    if (safeEpisodeIndex < episodes.size - 1) {
                        DialogActionButton("下一集") {
                            switchEpisode(roadIndex, safeEpisodeIndex + 1)
                        }
                    }
                }
            }
        }

        // 控制层（画中画模式隐藏）
        if (!inPip && controlsVisible && stage == PlayerStage.Ready) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.62f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.72f),
                            )
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        if (fullscreen) fullscreen = false else activity.finish()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = Color.White,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = initial.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${currentRoad?.name.orEmpty()} · ${currentEpisode?.name.orEmpty()}",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                // 播放/暂停
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = {
                            val prev = safeEpisodeIndex - 1
                            if (prev >= 0) switchEpisode(roadIndex, prev)
                        },
                        enabled = safeEpisodeIndex > 0,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "上一集",
                            tint = if (safeEpisodeIndex > 0) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(Modifier.width(26.dp))
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                            .clickable {
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                controlsVisible = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playing) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    Spacer(Modifier.width(26.dp))
                    IconButton(
                        onClick = {
                            val next = safeEpisodeIndex + 1
                            if (next < episodes.size) switchEpisode(roadIndex, next)
                        },
                        enabled = safeEpisodeIndex < episodes.size - 1,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "下一集",
                            tint = if (safeEpisodeIndex < episodes.size - 1) Color.White else Color.White.copy(alpha = 0.3f),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp)
                ) {
                    val durationSafe = durationMs.coerceAtLeast(1L)
                    val currentFraction = (positionMs.toFloat() / durationSafe).coerceIn(0f, 1f)
                    val sliderValue = sliderPos ?: currentFraction
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(MediaUtil.formatTime(positionMs), color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = sliderValue,
                            onValueChange = { sliderPos = it },
                            onValueChangeFinished = {
                                val target = ((sliderPos ?: currentFraction) * durationMs).toLong()
                                exoPlayer.seekTo(target)
                                positionMs = target
                                sliderPos = null
                                controlsVisible = true
                            },
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(
                                thumbColor = OboiColors.Orange,
                                activeTrackColor = OboiColors.Orange,
                                inactiveTrackColor = Color.White.copy(alpha = 0.32f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                        )
                        Text(MediaUtil.formatTime(durationMs), color = Color.White, fontSize = 12.sp)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        PlayerBottomText("倍速 ${speed}x") { showSpeed = true }
                        val qualityText = when {
                            qualityIndex >= 0 && qualityList.getOrNull(qualityIndex) != null -> qualityList[qualityIndex].label
                            qualityList.isNotEmpty() -> "自动"
                            else -> "源画质"
                        }
                        PlayerBottomText("画质 $qualityText") { showQuality = true }
                        PlayerBottomText("选集") {
                            sheetRoadIndex = roadIndex
                            showEpisodes = true
                        }
                        PlayerBottomText(
                            text = if (danmakuEnabled && danmakuVisible) "弹幕 开" else "弹幕 关",
                            highlight = danmakuEnabled && danmakuVisible,
                        ) {
                            if (!danmakuEnabled || dandanAppId.isBlank() || dandanSecret.isBlank()) {
                                Toast.makeText(
                                    context,
                                    "请先在「我的 - 弹幕设置」配置弹弹play AppId/AppSecret",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                danmakuVisible = !danmakuVisible
                                if (danmakuVisible && danmakuComments.isEmpty() && !danmakuLoading) {
                                    danmakuReload++
                                }
                            }
                            controlsVisible = true
                        }
                        PlayerBottomText("投屏") {
                            showCast = true
                            controlsVisible = true
                        }
                        IconButton(
                            onClick = { enterPip() },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureInPictureAlt,
                                contentDescription = "画中画",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        IconButton(
                            onClick = { fullscreen = !fullscreen },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = "全屏",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // 投屏
    if (showCast) {
        val castUrl = resolved?.let { src ->
            when {
                src.isLocal -> null
                qualityIndex >= 0 && qualityIndex < src.variants.size -> src.variants[qualityIndex].url
                else -> src.url
            }
        }
        CastDialog(
            castUrl = castUrl,
            title = "${initial.title} - ${currentEpisode?.name.orEmpty()}",
            onDismiss = { showCast = false },
            onCastStart = { runCatching { exoPlayer.pause() } },
        )
    }

    // 选集
    if (showEpisodes) {
        val sheetRoad = initial.roads.getOrNull(sheetRoadIndex)
        val sheetEpisodes = sheetRoad?.episodes.orEmpty()
        PlayerSheet(title = "选集", onDismiss = { showEpisodes = false }) {
            if (initial.roads.size > 1) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    initial.roads.forEachIndexed { index, road ->
                        val selected = index == sheetRoadIndex
                        Text(
                            text = road.name,
                            fontSize = 12.sp,
                            color = if (selected) Color.Black else Color.White,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (selected) OboiColors.Orange else Color(0xFF2C2825))
                                .clickable { sheetRoadIndex = index }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(sheetEpisodes) { index, episode ->
                    val isCurrent = sheetRoadIndex == roadIndex && index == safeEpisodeIndex
                    Text(
                        text = episode.name,
                        fontSize = 13.sp,
                        color = if (isCurrent) OboiColors.Orange else Color(0xFFEDE8E2),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isCurrent) Color(0xFF2C2825) else Color.Transparent)
                            .clickable { switchEpisode(sheetRoadIndex, index) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }

    // 画质
    if (showQuality) {
        PlayerSheet(title = "画质（最高支持 4K）", onDismiss = { showQuality = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                QualityRow(
                    title = "自动（最高 4K）",
                    subtitle = if (qualityList.isEmpty()) "按默认画质播放源文件" else "按网络情况自动选择，上限 4K",
                    selected = qualityIndex == -1,
                    onClick = { applyQuality(-1) },
                )
                qualityList.forEachIndexed { index, variant ->
                    QualityRow(
                        title = variant.label,
                        subtitle = variant.summary,
                        selected = qualityIndex == index,
                        onClick = { applyQuality(index) },
                    )
                }
                if (qualityList.isEmpty()) {
                    Text(
                        text = "当前视频源只有一个清晰度，切换其他来源可能获得更多画质",
                        fontSize = 12.sp,
                        color = Color(0xFF9C938B),
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp, bottom = 4.dp),
                    )
                }
            }
        }
    }

    // 倍速
    if (showSpeed) {
        PlayerSheet(title = "播放倍速", onDismiss = { showSpeed = false }) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(speedOptions) { option ->
                    val selected = speed == option
                    Text(
                        text = "${option}x",
                        fontSize = 13.sp,
                        color = if (selected) OboiColors.Orange else Color(0xFFEDE8E2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color(0xFF2C2825) else Color.Transparent)
                            .clickable {
                                speed = option
                                AppStore.setPreferredSpeed(option)
                                showSpeed = false
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                    )
                }
            }
        }
    }
}

private const val DEFAULT_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

@Composable
private fun PlayerBottomText(text: String, highlight: Boolean = false, onClick: () -> Unit) {
    Text(
        text = text,
        color = if (highlight) OboiColors.Orange else Color.White,
        fontSize = 12.sp,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
    )
}

@Composable
private fun DialogActionButton(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = Color.White,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(OboiColors.Orange)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 9.dp),
    )
}

@Composable
private fun PlayerSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF1C1A18),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(10.dp))
                content()
            }
        }
    }
}

@Composable
private fun QualityRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF2C2825) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) OboiColors.Orange else Color(0xFFEDE8E2),
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = Color(0xFF9C938B),
                )
            }
        }
        if (selected) {
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(OboiColors.Orange)
            )
        }
    }
}

private suspend fun fetchPlaylistText(url: String, headers: Map<String, String>): String? =
    withContext(Dispatchers.IO) {
        try {
            val builder = Request.Builder().url(url)
            headers.forEach { (k, v) -> builder.header(k, v) }
            playlistClient.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                resp.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }

private suspend fun prepareSource(
    rawUrl: String,
    method: String,
    body: String?,
    headers: Map<String, String>,
    cacheDir: File,
): ResolvedSource = withContext(Dispatchers.IO) {
    var url = rawUrl
    var playlistText: String? = body
    val looksLikeM3u = url.contains(".m3u8", ignoreCase = true) || MediaUtil.isPlaylistText(body)
    val directFile = url.substringBefore('?').lowercase().let {
        it.endsWith(".mp4") || it.endsWith(".flv") || it.endsWith(".mkv")
    }
    if (playlistText == null && looksLikeM3u) {
        playlistText = fetchPlaylistText(url, headers)
    }
    if (playlistText != null && MediaUtil.isPlaylistText(playlistText)) {
        val playlist = playlistText
        val base = url
        var playUrl = url
        var isLocal = false
        if (method.uppercase() != "GET") {
            val abs = MediaUtil.absolutizePlaylist(playlist, base)
            val file = File(cacheDir, "oboi_${abs.hashCode()}.m3u8")
            file.writeText(abs)
            playUrl = file.absolutePath
            isLocal = true
        }
        val variants = if (MediaUtil.isMasterPlaylist(playlist)) {
            MediaUtil.parseMasterPlaylist(playlist, base)
        } else {
            emptyList()
        }
        ResolvedSource(
            url = playUrl,
            isLocal = isLocal,
            headers = headers,
            mime = MimeTypes.APPLICATION_M3U8,
            variants = variants,
        )
    } else {
        ResolvedSource(
            url = url,
            isLocal = false,
            headers = headers,
            mime = if (directFile) null else if (looksLikeM3u) MimeTypes.APPLICATION_M3U8 else null,
            variants = emptyList(),
        )
    }
}

private fun playResolved(
    player: ExoPlayer,
    context: Context,
    source: ResolvedSource,
    qualityIndex: Int,
    startPos: Long,
) {
    val url: String
    val mime: String?
    if (qualityIndex >= 0 && qualityIndex < source.variants.size) {
        url = source.variants[qualityIndex].url
        mime = MimeTypes.APPLICATION_M3U8
    } else {
        url = source.url
        mime = source.mime
    }
    val (maxW, maxH) = if (qualityIndex >= 0) {
        3840 to 2160
    } else if (AppStore.dataSaver.value) {
        // 省流模式：自动画质限制 720P
        1280 to 720
    } else {
        MediaUtil.qualityLimit(AppStore.preferredQuality.value)
    }
    player.trackSelectionParameters = player.trackSelectionParameters
        .buildUpon()
        .setMaxVideoSize(maxW, maxH)
        .build()

    val httpFactory = DefaultHttpDataSource.Factory()
        .setDefaultRequestProperties(source.headers)
        .setConnectTimeoutMs(15000)
        .setReadTimeoutMs(20000)
        .setAllowCrossProtocolRedirects(true)
    val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
    val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

    val uri = if (source.isLocal && qualityIndex < 0) {
        Uri.fromFile(File(url))
    } else {
        Uri.parse(url)
    }
    val itemBuilder = MediaItem.Builder().setUri(uri)
    if (mime != null) itemBuilder.setMimeType(mime)
    val mediaSource = mediaSourceFactory.createMediaSource(itemBuilder.build())
    player.setMediaSource(mediaSource, startPos.coerceAtLeast(0))
    player.prepare()
    player.playWhenReady = true
}
