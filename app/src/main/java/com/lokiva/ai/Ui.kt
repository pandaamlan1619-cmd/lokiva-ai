package com.lokiva.ai

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp

val Neon = Color(0xFFA855F7)
val Violet = Color(0xFF5B21B6)
val Mist = Color(0xFFC4B5D9)
val Night = Brush.verticalGradient(listOf(Color(0xFF1C0836), Color.Black))

@Composable
fun LokivaTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(primary = Neon, background = Color.Black, onSurface = Color.White),
) { Surface(color = Color.Black, contentColor = Color.White, content = content) }

@Composable
fun Glass(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.clip(shape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Brush.linearGradient(listOf(Neon.copy(0.7f), Color.White.copy(0.05f))), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(20.dp),
        content = content,
    )
}

@Composable
fun NeonButton(text: String, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val size by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")
    Box(
        Modifier.fillMaxWidth().scale(size).clip(RoundedCornerShape(50))
            .background(Brush.horizontalGradient(listOf(Violet, Neon)))
            .clickable(source, indication = null, onClick = onClick).padding(16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.titleMedium) }
}
