package com.danszzz.plyzer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danszzz.plyzer.R
import com.danszzz.plyzer.game.PlayedMove

@Composable
fun MoveList(
    moveHistory: List<PlayedMove>,
    previewIndex: Int?,
    onMoveTapped: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (moveHistory.isEmpty()) return

    val listState = rememberLazyListState()

    // Auto-scroll move strip to last move
    LaunchedEffect(moveHistory.size) {
        if (moveHistory.isNotEmpty()) {
            runCatching {
                listState.scrollToItem(moveHistory.lastIndex)
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp)),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 1.dp
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                val isSelected = previewIndex == -1
                Box(
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent)
                        .border(
                            width = if (isSelected) 1.dp else 0.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.outline else Color.Transparent,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .clickable { onMoveTapped(if (isSelected) null else -1) }
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "Start",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            itemsIndexed(moveHistory) { index, playedMove ->
                val isSelected = (previewIndex == index) || (previewIndex == null && index == moveHistory.lastIndex)
                val label = playedMove.evaluation?.label
                val symbol = label?.symbol ?: ""

                // Neutral white/light-gray border for selected move chip (Section E rule 3)
                val bg = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent
                val borderColor = if (isSelected) MaterialTheme.colorScheme.outline else Color.Transparent

                Row(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(bg)
                        .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                        .clickable { onMoveTapped(if (isSelected && previewIndex != null) null else index) }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (playedMove.ply % 2 != 0) {
                        Text(
                            text = "${playedMove.moveNumber}.",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(end = 3.dp)
                        )
                    }

                    Text(
                        text = playedMove.san,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (symbol.isNotEmpty()) {
                        Text(
                            text = " $symbol",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (label != null) Color(label.colorHex) else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
