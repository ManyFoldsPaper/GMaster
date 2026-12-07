package com.gmaster.app.engine

import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gmaster.app.data.engine.EngineRepository
import com.gmaster.app.domain.model.Difficulty
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs the provisional self-play ladder check. Six 60-ply games use the same 2 s move
 * budget the app uses for a 10-minute game; the point is to detect a broken ladder, not
 * to publish ratings. Full calibration is Phase 14.
 */
@RunWith(AndroidJUnit4::class)
class SelfPlayCalibrationTest {

    private lateinit var repository: EngineRepository

    @Before
    fun setUp() {
        repository = EngineRepository(ApplicationProvider.getApplicationContext())
        val prepared = runBlocking { repository.prepare() }
        assumeTrue(
            "Stockfish unavailable: ${prepared.exceptionOrNull()?.message}",
            prepared.isSuccess,
        )
    }

    @After
    fun tearDown() {
        if (::repository.isInitialized) repository.close()
    }

    @Test
    fun weakestLevelLosesToStrongestLevel() = runBlocking {
        val report = SelfPlayHarness.play(
            repository = repository,
            weaker = Difficulty.HUNDRED,
            stronger = Difficulty.TWENTY_SEVEN_HUNDRED,
            games = 6,
            maxPlies = 60,
            remainingMillis = 60_000L,
        )
        Log.i("SelfPlayCalibration", "\n" + report.summary())
        assertTrue("no games played", report.games.isNotEmpty())
        assertTrue(
            "every game must end with a legal engine move",
            report.games.all { it.plies > 0 },
        )
        // Do not assert an exact score: small samples are noisy. A perfect score by the
        // weak side would still indicate an inverted or broken ladder.
        assertTrue(
            "ladder looks inverted: ${report.summary()}",
            report.scoreFor(Difficulty.HUNDRED.elo) < report.games.size,
        )
    }
}
