package com.batya.oncampus.ui.components

import android.text.format.DateUtils
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.batya.oncampus.data.model.Signal
import com.batya.oncampus.ui.theme.OnCampusTheme

@Composable
fun SignalItem(
    signal: Signal,
    distanceMeters: Double? = null,
    currentTime: Long = System.currentTimeMillis(),
    userReaction: String? = null,
    onReact: (String) -> Unit = {},
    onClick: () -> Unit = {}
) {
    val remainingMillis = signal.expiryTimestamp - currentTime
    val remainingMinutes = (remainingMillis / 60000).coerceAtLeast(0)
    
    val relativeTime = DateUtils.getRelativeTimeSpanString(
        signal.timestamp,
        currentTime,
        DateUtils.MINUTE_IN_MILLIS
    ).toString()

    val distanceText = distanceMeters?.let {
        if (it < 1000) {
            "${it.toInt()}m away"
        } else {
            "${(it / 1000).format(1)}km away"
        }
    }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = MaterialTheme.shapes.large
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = signal.category,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (distanceText != null) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = distanceText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = relativeTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            // Optional photo attached to this signal.
            if (signal.imageUrl.isNotBlank()) {
                coil.compose.AsyncImage(
                    model = signal.imageUrl,
                    contentDescription = "Signal photo",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .padding(bottom = 8.dp)
                )
            }

            Text(
                text = signal.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    lineHeight = 24.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReactionButton(
                        icon = Icons.Default.CheckCircle,
                        count = signal.confirmCount,
                        isSelected = userReaction == "confirm",
                        onClick = { onReact("confirm") }
                    )
                    ReactionButton(
                        icon = Icons.Default.Cancel,
                        count = signal.disputeCount,
                        isSelected = userReaction == "dispute",
                        onClick = { onReact("dispute") }
                    )
                    ReactionButton(
                        icon = Icons.Default.Favorite,
                        count = signal.thankCount,
                        isSelected = userReaction == "thank",
                        onClick = { onReact("thank") }
                    )
                }

                Text(
                    text = if (remainingMinutes > 0) "Expires in ${remainingMinutes}m" else "Expiring now",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (remainingMinutes < 15) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
fun ReactionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = color
            )
            if (count > 0) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = color
                )
            }
        }
    }
}

// Helper for formatting
private fun Double.format(digits: Int) = "%.${digits}f".format(this)

@Preview(showBackground = true)
@Composable
fun SignalItemPreview() {
    OnCampusTheme {
        Box(Modifier.padding(16.dp)) {
            SignalItem(
                signal = Signal(
                    text = "Free pizza at the union!",
                    category = "Event",
                    timestamp = System.currentTimeMillis() - 300000
                )
            )
        }
    }
}
