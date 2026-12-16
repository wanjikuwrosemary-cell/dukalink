package com.emvrm.dukalink.ui.screens.orders

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emvrm.dukalink.model.OrderStatus
import com.emvrm.dukalink.ui.LocalStrings
import com.emvrm.dukalink.ui.theme.LightPurple
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OrderStatusChip(status: OrderStatus, modifier: Modifier = Modifier) {
    val strings = LocalStrings.current
    val paid = status == OrderStatus.PAID
    val contentColor = if (paid) LightPurple else MaterialTheme.colorScheme.error
    val containerColor = if (paid) {
        LightPurple.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = strings.statusLabel(status),
            color = contentColor,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

fun formatOrderDate(millis: Long): String {
    if (millis <= 0L) return "Date not recorded"
    val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    return formatter.format(Date(millis))
}
