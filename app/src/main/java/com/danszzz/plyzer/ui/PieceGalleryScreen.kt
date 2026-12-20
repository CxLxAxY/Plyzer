package com.danszzz.plyzer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.danszzz.plyzer.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PieceGalleryScreen(
    onBackTapped: () -> Unit
) {
    val pieces = listOf(
        R.drawable.piece_wk to "wk", R.drawable.piece_wq to "wq", R.drawable.piece_wb to "wb",
        R.drawable.piece_wn to "wn", R.drawable.piece_wr to "wr", R.drawable.piece_wp to "wp",
        R.drawable.piece_bk to "bk", R.drawable.piece_bq to "bq", R.drawable.piece_bb to "bb",
        R.drawable.piece_bn to "bn", R.drawable.piece_br to "br", R.drawable.piece_bp to "bp"
    )

    val sizes = listOf(32.dp, 48.dp, 64.dp)
    val lightSquare = Color(0xFFEEEED2)
    val darkSquare = Color(0xFF769656)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Developer: Piece Gallery") },
                navigationIcon = {
                    IconButton(onClick = onBackTapped) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "12 PNG Pieces (512x512, nodpi) at 32dp, 48dp, 64dp",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            sizes.forEach { sizeDp ->
                Text(
                    text = "Size: $sizeDp",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                // Light Square Row
                Text(text = "Light Squares (#EEEED2)", style = MaterialTheme.typography.bodySmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    pieces.forEach { (resId, name) ->
                        Box(
                            modifier = Modifier
                                .size(sizeDp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(lightSquare),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = resId),
                                contentDescription = name,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Dark Square Row
                Text(text = "Dark Squares (#769656)", style = MaterialTheme.typography.bodySmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    pieces.forEach { (resId, name) ->
                        Box(
                            modifier = Modifier
                                .size(sizeDp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(darkSquare),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = resId),
                                contentDescription = name,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}
