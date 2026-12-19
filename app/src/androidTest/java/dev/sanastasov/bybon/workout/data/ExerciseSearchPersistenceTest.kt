package dev.sanastasov.bybon.workout.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.sanastasov.bybon.data.BybonDatabase
import dev.sanastasov.bybon.data.OpenSessionIndexCallback
import dev.sanastasov.bybon.workout.domain.BodyPart
import dev.sanastasov.bybon.workout.domain.Equipment
import dev.sanastasov.bybon.workout.domain.ExerciseQuery
import dev.sanastasov.bybon.workout.domain.ExerciseSort
import dev.sanastasov.bybon.workout.domain.matchesExerciseQuery
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseSearchPersistenceTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val db = Room.inMemoryDatabaseBuilder<BybonDatabase>(context)
        .setDriver(AndroidSQLiteDriver())
        .addCallback(OpenSessionIndexCallback())
        .build()

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun missingQueryReturnsTheCatalog() = runBlocking {
        val repository = repository()
        val catalog = repository.exercises().first().map { it.id }
        val byTimes = repository.exercises(sort = ExerciseSort.TimesPerformed).first().map { it.id }
        assertEquals(catalog, repository.exercises(query = null).first().map { it.id })
        assertEquals(
            byTimes,
            repository.exercises(sort = ExerciseSort.TimesPerformed, query = null).first().map { it.id },
        )
    }

    @Test
    fun curlMatchesExerciseNames() = runBlocking {
        val ids = assertSearch(ExerciseQuery("curl"))
        assertTrue("incline-db-curl" in ids)
        assertTrue("bench-press" !in ids)
    }

    @Test
    fun nameMatchIsCaseInsensitive() = runBlocking {
        val ids = assertSearch(ExerciseQuery("CURL"))
        assertTrue("incline-db-curl" in ids)
        assertTrue("bench-press" !in ids)
    }

    @Test
    fun upperArmsMatchesTheBodyPartLabel() = runBlocking {
        val ids = assertSearch(ExerciseQuery("upper arms"))
        val matches = repository().exercises(query = ExerciseQuery("upper arms")).first()
        assertTrue(matches.any { it.bodyPart == BodyPart.UpperArms })
        assertTrue("squat" !in ids)
    }

    @Test
    fun upperArmsEnumNameMatchesTheBodyPart() = runBlocking {
        val ids = assertSearch(ExerciseQuery("UpperArms"))
        val matches = repository().exercises(query = ExerciseQuery("UpperArms")).first()
        assertTrue(matches.any { it.bodyPart == BodyPart.UpperArms })
        assertTrue("squat" !in ids)
    }

    @Test
    fun machineMatchesEquipment() = runBlocking {
        val matches = repository().exercises(query = ExerciseQuery("machine")).first()
        assertSearch(ExerciseQuery("machine"))
        assertTrue(matches.any { it.equipment == Equipment.Machine })
    }

    @Test
    fun assistedMatchesEquipment() = runBlocking {
        val ids = assertSearch(ExerciseQuery("assisted"))
        assertTrue("assisted-pull-ups" in ids)
    }

    @Test
    fun bicepsMatchesMuscles() = runBlocking {
        val matches = repository().exercises(query = ExerciseQuery("biceps")).first()
        assertSearch(ExerciseQuery("biceps"))
        assertTrue(
            matches.any { exercise ->
                exercise.primaryMuscles.any { it.contains("biceps") } ||
                    exercise.secondaryMuscles.any { it.contains("biceps") }
            },
        )
    }

    @Test
    fun bicepsBrachiiMatchesUnderscoredMuscles() = runBlocking {
        val matches = repository().exercises(query = ExerciseQuery("biceps brachii")).first()
        assertSearch(ExerciseQuery("biceps brachii"))
        assertTrue(
            matches.any { exercise ->
                "biceps_brachii" in exercise.primaryMuscles ||
                    "biceps_brachii" in exercise.secondaryMuscles
            },
        )
    }

    @Test
    fun pectoralisMajorMatchesUnderscoredMuscles() = runBlocking {
        val ids = assertSearch(ExerciseQuery("pectoralis major"))
        assertTrue("bench-press" in ids)
    }

    @Test
    fun pullUpMatchesTheEquipmentSlug() = runBlocking {
        val ids = assertSearch(ExerciseQuery("pull up"))
        assertTrue("assisted-pull-ups" in ids)
    }

    @Test
    fun smithMatchesTheEquipmentSlug() = runBlocking {
        val ids = assertSearch(ExerciseQuery("smith"))
        assertTrue("smith-machine-squat" in ids)
    }

    @Test
    fun percentIsMatchedLiterally() = runBlocking {
        assertEquals(emptyList(), assertSearch(ExerciseQuery("%")))
    }

    @Test
    fun underscoreIsMatchedLiterally() = runBlocking {
        val ids = assertSearch(ExerciseQuery("_"))
        assertTrue("iso-lat-row" in ids)
    }

    @Test
    fun backslashIsMatchedLiterally() = runBlocking {
        assertEquals(emptyList(), assertSearch(ExerciseQuery("\\")))
    }

    @Test
    fun descriptionIsNotSearched() = runBlocking {
        val ids = assertSearch(ExerciseQuery("pin-loaded"))
        assertTrue("iso-lat-row" !in ids)
    }

    @Test
    fun tagsAreNotSearched() = runBlocking {
        val ids = assertSearch(ExerciseQuery("powerlifting"))
        assertTrue("bench-press" !in ids)
    }

    @Test
    fun exerciseIdsAndQueryBothApply() = runBlocking {
        val repository = repository()
        val catalog = repository.exercises().first()
        val ids = setOf("bench-press", "incline-db-curl", "squat")
        assertEquals(
            catalog.filter { it.id in ids && it.matchesExerciseQuery(ExerciseQuery("curl")) }.map { it.id },
            repository.exercises(ids, query = ExerciseQuery("curl")).first().map { it.id },
        )
    }

    private fun repository() = WorkoutsRepositoryImpl(
        db.exerciseDao(),
        db.workoutPlanDao(),
        db.workoutSessionDao(),
        db.weightEntryDao(),
    )

    private suspend fun assertSearch(query: ExerciseQuery): List<String> {
        val repository = repository()
        val catalog = repository.exercises().first()
        val byTimes = repository.exercises(sort = ExerciseSort.TimesPerformed).first()
        val matches = repository.exercises(query = query).first().map { it.id }
        assertEquals(
            catalog.filter { it.matchesExerciseQuery(query) }.map { it.id },
            matches,
        )
        assertEquals(
            byTimes.filter { it.matchesExerciseQuery(query) }.map { it.id },
            repository.exercises(sort = ExerciseSort.TimesPerformed, query = query)
                .first()
                .map { it.id },
        )
        return matches
    }
}
