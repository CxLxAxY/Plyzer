package com.danszzz.plyzer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.danszzz.plyzer.R
import com.danszzz.plyzer.analysis.MoveLabel
import com.danszzz.plyzer.analysis.UserMoveEvaluation
import com.danszzz.plyzer.game.PlayedMove
import com.github.bhlangonijr.chesslib.Side

@Composable
fun MoveFeedbackCard(
    evaluation: UserMoveEvaluation?,
    playedMove: PlayedMove? = null,
    isLowDepth: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (evaluation == null) return

    val label = evaluation.label
    val badgeColor = Color(label.colorHex)
    val isWarning = label == MoveLabel.MISTAKE || label == MoveLabel.BLUNDER || label == MoveLabel.MISS

    val cardBg = if (isWarning) {
        badgeColor.copy(alpha = 0.15f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val formattedMoveSan = if (playedMove != null) {
        if (playedMove.ply % 2 != 0) "${playedMove.moveNumber}.${playedMove.san}" else "${playedMove.moveNumber}...${playedMove.san}"
    } else {
        evaluation.moveSan
    }

    val playerSubtitle = if (playedMove != null) {
        if (playedMove.side == Side.WHITE) {
            stringResource(R.string.played_by_white, playedMove.san)
        } else {
            stringResource(R.string.played_by_black, playedMove.san)
        }
    } else {
        evaluation.explanationText.asString()
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(
                width = if (isWarning) 1.5.dp else 1.dp,
                color = if (isWarning) badgeColor else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp)
            ),
        color = cardBg
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = label.iconRes),
                        contentDescription = stringResource(label.stringRes),
                        modifier = Modifier.size(28.dp),
                        contentScale = ContentScale.Fit
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Column {
                        Text(
                            text = "$formattedMoveSan • ${stringResource(label.stringRes)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isWarning) badgeColor else MaterialTheme.colorScheme.onSurface
                        )

                        Text(
                            text = "$playerSubtitle (${evaluation.explanationText.asString()})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (evaluation.trapDetail != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = evaluation.trapDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = badgeColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (isWarning && evaluation.engineBestMoveSan != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .background(badgeColor.copy(alpha = 0.2f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.best_move_suggestion, evaluation.engineBestMoveSan),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (isLowDepth) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.low_depth_warning),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
