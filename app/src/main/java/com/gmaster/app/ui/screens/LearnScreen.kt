package com.gmaster.app.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.gmaster.app.ui.components.GmSectionCard
import com.gmaster.app.ui.components.PlannedBullet
import com.gmaster.app.ui.components.StatusBadge

private data class CoursePreview(
    val level: String,
    val title: String,
    val description: String,
    val topics: List<String>,
)

private val courses = listOf(
    CoursePreview(
        level = "BEGINNER",
        title = "From zero to a real game",
        description = "Board, pieces, rules and the first checkmates.",
        topics = listOf(
            "Board and piece movement",
            "Check, checkmate and stalemate",
            "Castling, en passant and promotion",
            "Opening principles and basic tactics",
            "Basic checkmate patterns",
        ),
    ),
    CoursePreview(
        level = "INTERMEDIATE",
        title = "Build plans, win material",
        description = "Development, structure and calculation.",
        topics = listOf(
            "Center control and development",
            "Forks, pins and tactical combinations",
            "Pawn structures and middlegame plans",
            "Basic endgames and calculation technique",
        ),
    ),
    CoursePreview(
        level = "ADVANCED",
        title = "Think like a competitor",
        description = "Opening theory, strategy and difficult endings.",
        topics = listOf(
            "Opening theory and repertoire ideas",
            "Positional sacrifices and imbalances",
            "Rook and minor-piece endgames",
            "Defensive technique and strategic planning",
        ),
    ),
    CoursePreview(
        level = "EXPERT",
        title = "Tournament-level preparation",
        description = "Deep calculation and grandmaster concepts.",
        topics = listOf(
            "Advanced opening preparation",
            "Complex positional play",
            "Dynamic imbalances and deep calculation",
            "Advanced endgame theory and tournament prep",
        ),
    ),
)

@Composable
fun LearnScreen(modifier: Modifier = Modifier) {
    PlannedPhaseScreen(
        phase = "PHASE 8",
        headline = "A complete path from first move to expert",
        description = "Lessons will combine clear explanations with interactive positions, " +
            "guided demonstrations, exercises and knowledge checks. Coaches explain in " +
            "their own voice while the chess content stays verified.",
        planned = listOf(
            "Four structured courses: Beginner, Intermediate, Advanced, Expert",
            "Interactive FEN positions and guided move sequences",
            "Exercises graded by real chess rules",
            "Coach narration with distinct personalities",
            "Progress tracking, prerequisites and next-lesson suggestions",
            "Fully offline, versioned lesson content",
        ),
        icon = Icons.Outlined.School,
        modifier = modifier,
    ) {
        courses.forEach { course ->
            GmSectionCard(
                title = course.title,
                subtitle = course.description,
                trailing = { StatusBadge(text = course.level) },
            ) {
                course.topics.forEach { topic -> PlannedBullet(topic) }
            }
        }
    }
}
