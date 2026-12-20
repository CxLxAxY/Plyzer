package com.danszzz.plyzer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side

@Composable
fun PromotionDialog(
    sideToMove: Side,
    onPieceSelected: (Piece) -> Unit,
    onDismiss: () -> Unit
) {
    val pieces = if (sideToMove == Side.WHITE) {
        listOf(
            Piece.WHITE_QUEEN to "♕",
            Piece.WHITE_ROOK to "♖",
            Piece.WHITE_BISHOP to "♗",
            Piece.WHITE_KNIGHT to "♘"
        )
    } else {
        listOf(
            Piece.BLACK_QUEEN to "♛",
            Piece.BLACK_ROOK to "♜",
            Piece.BLACK_BISHOP to "♝",
            Piece.BLACK_KNIGHT to "♞"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Bidak Promosi", style = MaterialTheme.typography.titleMedium) },
        text = {
            Row(
                modifier = Modifier.padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                pieces.forEach { (piece, symbol) ->
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { onPieceSelected(piece) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = symbol,
                            fontSize = 32.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {}
    )
}
