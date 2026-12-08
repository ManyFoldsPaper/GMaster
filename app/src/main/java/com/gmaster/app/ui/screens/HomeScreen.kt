package com.gmaster.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gmaster.app.domain.model.CoachId
import com.gmaster.app.ui.components.CoachAvatar
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.MetricTile
import com.gmaster.app.ui.components.PlannedBullet
import com.gmaster.app.ui.components.StatusBadge
import com.gmaster.app.ui.navigation.Destination
import com.gmaster.app.ui.theme.LocalGMasterColors
import com.gmaster.app.ui.theme.ThemeStyle
import kotlin.math.abs

@Composable
fun HomeScreen(
    onNavigate: (Destination) -> Unit,
    gameCount: Int,
    puzzleSolved: Int = 0,
    modifier: Modifier = Modifier,
) {
    val gmColors = LocalGMasterColors.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(gmColors.heroStart, gmColors.heroEnd),
                        ),
                    )
                    .padding(20.dp),
            ) {
                if (gmColors.style == ThemeStyle.MATERIAL3) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 54.dp, y = (-48).dp)
                            .size(150.dp)
                            .clip(CircleShape)
                            .background(gmColors.cardTintA.copy(alpha = 0.28f)),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 40.dp, y = 56.dp)
                            .size(130.dp)
                            .clip(CircleShape)
                            .background(gmColors.cardTintB.copy(alpha = 0.22f)),
                    )
                }
                Column {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = gmColors.onHero.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = "PHASE 7 · VERIFIED TACTICS",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = gmColors.onHero,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Your next move\nstarts here.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = gmColors.onHero,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Play a real Stockfish opponent offline at 16 strengths, " +
                            "with legal moves, clocks, real evaluation and saved games.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = gmColors.onHero.copy(alpha = 0.9f),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { onNavigate(Destination.PLAY) },
                            colors = if (gmColors.style == ThemeStyle.CHESS_COM) {
                                ButtonDefaults.buttonColors(
                                    containerColor = gmColors.accent,
                                    contentColor = Color.White,
                                )
                            } else {
                                ButtonDefaults.buttonColors(
                                    containerColor = gmColors.onHero,
                                    contentColor = gmColors.heroStart,
                                )
                            },
                            shape = when (gmColors.style) {
                                ThemeStyle.HOLO -> RoundedCornerShape(1.dp)
                                ThemeStyle.MATERIAL3 -> RoundedCornerShape(50)
                                else -> MaterialTheme.shapes.small
                            },
                        ) {
                            Text("Play Stockfish")
                        }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { onNavigate(Destination.PUZZLES) }) {
                            Text(
                                text = "Puzzles",
                                color = gmColors.onHero,
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionCard(
                    icon = Icons.Outlined.PlayArrow,
                    title = "Play",
                    subtitle = "100–2700 Elo",
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Destination.PLAY) },
                )
                QuickActionCard(
                    icon = Icons.Outlined.Extension,
                    title = "Puzzles",
                    subtitle = "240 verified",
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Destination.PUZZLES) },
                )
                QuickActionCard(
                    icon = Icons.Outlined.School,
                    title = "Learn",
                    subtitle = "Four courses",
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Destination.LEARN) },
                )
            }
        }

        item {
            GmSectionCard(
                title = "Your coaches",
                subtitle = "Different voices. Same ruthless chess accuracy.",
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CoachId.entries) { coach ->
                        OutlinedCard(
                            onClick = { onNavigate(Destination.PLAY) },
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CoachAvatar(coach = coach, size = 30)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = coach.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    Text(
                                        text = coach.tagline,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = gmColors.mutedText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            GmSectionCard(
                title = "Your training",
                subtitle = "No invented numbers. These become real as features land.",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Estimated strength",
                        value = "—",
                        note = "Assessment in Phase 6",
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Games played",
                        value = gameCount.toString(),
                        note = "Saved on this device",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Puzzles solved",
                        value = puzzleSolved.toString(),
                        note = "Verified attempts",
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Lessons complete",
                        value = "—",
                        note = "Learn in Phase 8",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            GmSectionCard(
                title = "What is being built",
                subtitle = "A strict phased roadmap. This build does not pretend.",
            ) {
                PlannedBullet("A complete, tested chess board with clocks — available now")
                PlannedBullet("Stockfish 100–2700 with real analysis — available now")
                PlannedBullet("Five fact-checked coach personalities (Phase 4)")
                PlannedBullet("Offline voice, assessment, puzzles, lessons (Phases 5–8)")
                PlannedBullet("Post-game interrogation and adaptive training (Phases 9–10)")
                PlannedBullet("Coach battles, four themes, tablet mode (Phases 11–13)")
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = gmColors.accentSoft,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WifiOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Offline-first. No account. No tracking. Your data stays on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val gm = LocalGMasterColors.current
    val tint = when (gm.style) {
        ThemeStyle.MATERIAL3 -> {
            val palette = listOf(gm.cardTintA, gm.cardTintB, gm.cardTintC)
            palette[abs(title.hashCode()) % palette.size]
        }
        else -> MaterialTheme.colorScheme.surface
    }
    val shape = when (gm.style) {
        ThemeStyle.MATERIAL3 -> RoundedCornerShape(24.dp)
        ThemeStyle.HOLO -> RoundedCornerShape(1.dp)
        ThemeStyle.AERO -> RoundedCornerShape(10.dp)
        ThemeStyle.CHESS_COM -> MaterialTheme.shapes.medium
    }
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = tint),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (gm.style == ThemeStyle.AERO) 2.dp else 0.dp,
        ),
        border = if (gm.style == ThemeStyle.MATERIAL3) {
            null
        } else {
            BorderStroke(1.dp, gm.cardBorderColor)
        },
    ) {
        Column(Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (gm.style == ThemeStyle.MATERIAL3) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (gm.style == ThemeStyle.MATERIAL3) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = gm.mutedText,
            )
        }
    }
}
