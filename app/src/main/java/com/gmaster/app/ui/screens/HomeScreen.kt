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
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.sp
import com.gmaster.app.data.prefs.UserSettings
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
    settings: UserSettings,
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
                if (gmColors.style == ThemeStyle.CHESS_COM) {
                    Text(
                        text = "♞",
                        fontSize = 168.sp,
                        color = gmColors.onHero.copy(alpha = 0.07f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 24.dp, y = (-30).dp),
                    )
                }
                Column {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = gmColors.onHero.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = "TODAY'S TRAINING",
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
                        text = "Solve verified tactics, then test them against a real " +
                            "Stockfish opponent. Everything runs on this device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = gmColors.onHero.copy(alpha = 0.88f),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { onNavigate(Destination.PUZZLES) },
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
                            Text("Train tactics")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = { onNavigate(Destination.PLAY) },
                            border = BorderStroke(
                                1.dp,
                                gmColors.onHero.copy(alpha = 0.45f),
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = gmColors.onHero,
                            ),
                            shape = when (gmColors.style) {
                                ThemeStyle.HOLO -> RoundedCornerShape(1.dp)
                                ThemeStyle.MATERIAL3 -> RoundedCornerShape(50)
                                else -> MaterialTheme.shapes.small
                            },
                        ) {
                            Text("Play Stockfish")
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        HeroStat("${settings.assessmentElo.takeIf { it > 0 } ?: "—"}", "Strength")
                        HeroStat("${settings.puzzleRating}", "Puzzle rating")
                        HeroStat(puzzleSolved.toString(), "Solved")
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
                    subtitle = "240 verified · offline",
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(Destination.PUZZLES) },
                )
                QuickActionCard(
                    icon = Icons.Outlined.School,
                    title = "Learn",
                    subtitle = "Lessons coming next",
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
                subtitle = "Measured on this device. No invented numbers.",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricTile(
                        label = "Estimated strength",
                        value = settings.assessmentElo.takeIf { it > 0 }?.toString() ?: "—",
                        note = if (settings.assessmentElo > 0) {
                            "${settings.assessmentLow}–${settings.assessmentHigh}"
                        } else {
                            "Not measured yet"
                        },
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
                        label = "Puzzle rating",
                        value = settings.puzzleRating.toString(),
                        note = "Local estimate",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            GmSectionCard(
                title = "A simple training loop",
                subtitle = "Short, repeatable sessions beat marathon clicking.",
            ) {
                FocusRow("01", "Warm up", "Solve a few puzzles near your rating.")
                FocusRow("02", "Play", "Take the ideas into a real Stockfish game.")
                FocusRow("03", "Return", "Due reviews come back when they matter.")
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
private fun HeroStat(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = LocalGMasterColors.current.onHero,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalGMasterColors.current.onHero.copy(alpha = 0.68f),
        )
    }
}

@Composable
private fun FocusRow(number: String, title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                text = number,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val shape = when (gm.style) {
        ThemeStyle.MATERIAL3 -> RoundedCornerShape(24.dp)
        ThemeStyle.HOLO -> RoundedCornerShape(1.dp)
        ThemeStyle.AERO -> RoundedCornerShape(10.dp)
        ThemeStyle.CHESS_COM -> RoundedCornerShape(18.dp)
    }
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = tint),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (gm.style == ThemeStyle.CHESS_COM) 2.dp else if (gm.style == ThemeStyle.AERO) 2.dp else 0.dp,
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
