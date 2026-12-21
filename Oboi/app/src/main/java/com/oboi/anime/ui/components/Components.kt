package com.oboi.anime.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.oboi.anime.data.AnimeItem
import com.oboi.anime.ui.theme.OboiColors
import com.oboi.anime.util.RemoteImage

@Composable
fun Cover(
    url: String,
    modifier: Modifier = Modifier,
    radius: Int = 10,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackText: String? = null,
) {
    var failed by remember(url) { mutableStateOf(false) }
    val context = LocalContext.current

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius.dp))
            .background(OboiColors.SurfaceAlt)
    ) {
        if (url.isNotBlank() && !failed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(RemoteImage(url))
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale,
                placeholder = ColorPainter(OboiColors.SurfaceAlt),
                error = ColorPainter(OboiColors.SurfaceAlt),
                onError = { failed = true },
            )
        }
        if ((url.isBlank() || failed) && !fallbackText.isNullOrBlank()) {
            // 全线路加载失败时的兜底占位（保留版面结构，不做空洞灰块）
            val initialChar = fallbackText.trim().firstOrNull()?.toString() ?: ""
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = initialChar,
                    color = OboiColors.OrangeDeep,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                )
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .width(14.dp)
                        .height(2.dp)
                        .background(OboiColors.OrangeLine),
                )
            }
        }
    }
}

@Composable
fun ScoreText(score: Double, modifier: Modifier = Modifier) {
    if (score > 0) {
        Text(
            text = String.format("%.1f", score),
            modifier = modifier,
            color = OboiColors.Rating,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun AnimePosterCard(
    item: AnimeItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.clickable(onClick = onClick)) {
        Cover(
            url = item.coverUrl,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            radius = 10,
            fallbackText = item.title,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            color = OboiColors.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 18.sp,
        )
        if (item.score > 0) {
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(OboiColors.Orange)
                )
                Spacer(Modifier.width(4.dp))
                ScoreText(item.score)
                if (item.eps > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${item.eps}话",
                        color = OboiColors.TextHint,
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun AnimeRowCard(
    item: AnimeItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(
            url = item.coverUrl,
            modifier = Modifier
                .width(62.dp)
                .aspectRatio(2f / 3f),
            radius = 8,
            fallbackText = item.title,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = OboiColors.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.score > 0) {
                    ScoreText(item.score)
                    Spacer(Modifier.width(8.dp))
                }
                val sub = listOfNotNull(
                    item.date.takeIf { it.isNotBlank() },
                    item.platform.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = OboiColors.TextHint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
fun AnimeGrid(
    items: List<AnimeItem>,
    onOpen: (AnimeItem) -> Unit,
    columns: Int = 3,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.chunked(columns).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowItems.forEach { item ->
                    AnimePosterCard(
                        item = item,
                        onClick = { onOpen(item) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = OboiColors.Text,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                color = OboiColors.Orange,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun TagChip(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(OboiColors.OrangeSoft)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = OboiColors.OrangeDeep,
        fontSize = 11.sp,
    )
}

@Composable
fun LoadingBlock(text: String = "加载中…", modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(
            color = OboiColors.Orange,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = OboiColors.TextHint)
    }
}

@Composable
fun EmptyBlock(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = OboiColors.TextHint)
    }
}

@Composable
fun ErrorBlock(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = OboiColors.TextSub)
        if (onRetry != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "重试",
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, OboiColors.OrangeLine, RoundedCornerShape(8.dp))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 20.dp, vertical = 7.dp),
                color = OboiColors.OrangeDeep,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
fun SimpleTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(52.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = OboiColors.Text,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else {
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = OboiColors.Text,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}

@Composable
fun DividerLine(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(OboiColors.Line)
    )
}

fun String.ellipsis(max: Int): String = if (length > max) substring(0, max) + "…" else this

@Composable
fun ContinueWatchingCard(
    entry: com.oboi.anime.data.HistoryEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, OboiColors.Line, RoundedCornerShape(12.dp))
            .background(OboiColors.Bg)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(
            url = entry.cover,
            modifier = Modifier
                .width(56.dp)
                .aspectRatio(2f / 3f),
            radius = 8,
            fallbackText = entry.title,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = OboiColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${entry.ruleName} · ${entry.episodeName}",
                style = MaterialTheme.typography.bodySmall,
                color = OboiColors.TextSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "看到 ${com.oboi.anime.util.MediaUtil.formatTime(entry.positionMs)} / ${com.oboi.anime.util.MediaUtil.formatTime(entry.durationMs)}",
                fontSize = 11.sp,
                color = OboiColors.TextHint,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(OboiColors.Orange),
            contentAlignment = Alignment.Center,
        ) {
            Text("▶", color = Color.White, fontSize = 12.sp)
        }
    }
}
