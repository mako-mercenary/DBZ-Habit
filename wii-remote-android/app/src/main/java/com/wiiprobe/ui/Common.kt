package com.wiiprobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** A titled block of content. Every screen is a column of these. */
@Composable
fun Section(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** A label on the left and a value on the right. */
@Composable
fun KeyValue(label: String, value: String, valueColor: Color? = null) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(132.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor ?: MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/** A short paragraph of explanation. */
@Composable
fun Note(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}

/** Fixed-width text, for hex dumps and addresses. */
@Composable
fun Mono(text: String, color: Color? = null) {
    Text(
        text = text,
        fontFamily = FontFamily.Monospace,
        style = MaterialTheme.typography.bodySmall,
        color = color ?: MaterialTheme.colorScheme.onSurface,
    )
}

/** A thin line between items. */
@Composable
fun Line() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .padding(vertical = 0.dp)
            .background(Color(0x22FFFFFF)),
    )
}

/**
 * A bar that shows one value between -1 and +1, for an accelerometer axis.
 * The bar grows from the middle.
 */
@Composable
fun SignedBar(value: Float, color: Color) {
    val clamped = value.coerceIn(-2f, 2f) / 2f
    Box(
        Modifier
            .fillMaxWidth()
            .height(14.dp)
            .background(Color(0x1AFFFFFF), RoundedCornerShape(7.dp)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(kotlin.math.abs(clamped).coerceAtLeast(0.004f) * 0.5f)
                .height(14.dp)
                .align(if (clamped >= 0) Alignment.CenterStart else Alignment.CenterEnd)
                .background(color, RoundedCornerShape(7.dp)),
        )
        Box(
            Modifier
                .width(1.dp)
                .height(14.dp)
                .align(Alignment.Center)
                .background(Color(0x55FFFFFF)),
        )
    }
}

/** A box that fills when a button on the remote is down. */
@Composable
fun ButtonLamp(name: String, pressed: Boolean) {
    Box(
        Modifier
            .width(66.dp)
            .height(40.dp)
            .padding(3.dp)
            .background(
                if (pressed) StatusColors.pressed else Color(0x14FFFFFF),
                RoundedCornerShape(8.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (pressed) FontWeight.Bold else FontWeight.Normal,
            color = if (pressed) Color(0xFF00344A) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
