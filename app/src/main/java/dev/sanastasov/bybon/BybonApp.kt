package dev.sanastasov.bybon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.LocalResultEventBus
import androidx.navigation3.runtime.result.rememberResultEventBusNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavBackStackSerializer
import androidx.navigation3.runtime.serialization.NavKeySerializer
import androidx.navigation3.ui.NavDisplay
import dev.sanastasov.bybon.account.ui.AccountScreen
import dev.sanastasov.bybon.bodyweight.input.WeightInputScreen
import dev.sanastasov.bybon.main.MainModule
import dev.sanastasov.bybon.main.MainScreen
import dev.sanastasov.bybon.onermcalc.OneRmCalculatorScreen
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId
import dev.sanastasov.bybon.workout.ui.details.ExerciseDetailsScreen
import dev.sanastasov.bybon.workout.ui.details.ExerciseHistoryScreen
import dev.sanastasov.bybon.workout.ui.library.EXERCISE_LIBRARY_RESULT_KEY
import dev.sanastasov.bybon.workout.ui.library.ExerciseLibraryResult
import dev.sanastasov.bybon.workout.ui.library.ExerciseLibraryScreen
import dev.sanastasov.bybon.workout.ui.overview.WorkoutOverviewScreen
import dev.sanastasov.bybon.workout.ui.plans.EditPlanScreen
import dev.sanastasov.bybon.workout.ui.session.StartMode
import dev.sanastasov.bybon.workout.ui.session.WorkoutSessionScreen
import dev.sanastasov.bybon.workout.ui.summary.WorkoutSummaryScreen

typealias BackStack = NavBackStack<Screen>

@Composable
fun <T : NavKey> rememberNavBackStack(vararg elements: NavKey): NavBackStack<T> =
    rememberSerializable(
        serializer = NavBackStackSerializer(elementSerializer = NavKeySerializer()),
    ) {
        @Suppress("UNCHECKED_CAST")
        NavBackStack(*elements) as NavBackStack<T>
    }

@Suppress("LongMethod")
@Composable
fun MainModule.BybonApp(
    openSession: OpenSessionRequest = OpenSessionRequest.None,
    openAccount: OpenAccountRequest = OpenAccountRequest.None,
) {
    val backStack: BackStack = rememberNavBackStack(Screen.MainScreen)
    OpenFromIntent(openSession, openAccount, backStack)
    NavDisplay(
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
            rememberResultEventBusNavEntryDecorator(),
        ),
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = { key ->
            when (key) {
                Screen.MainScreen -> NavEntry(key) {
                    MainScreen(
                        onNavigateToWeightEntry = { backStack.add(Screen.WeightEntryScreen) },
                        onNavigateToStartSession = {
                            backStack.add(Screen.WorkoutSession(it.id, StartMode.Resume))
                        },
                        onNavigateToOverview = { backStack.add(Screen.WorkoutOverview(it.id)) },
                        onNavigateToEditPlan = { backStack.add(Screen.EditPlan(it.id)) },
                        onNavigateToSummary = { sessionId ->
                            backStack.add(Screen.WorkoutSummary(sessionId))
                        },
                        onNavigateToOneRmCalculator = { backStack.add(Screen.OneRmCalculator) },
                        onNavigateToExerciseLibrary = {
                            backStack.add(Screen.ExerciseLibrary(picker = false))
                        },
                        onNavigateToAccount = { backStack.add(Screen.Account) },
                    )
                }

                is Screen.WorkoutOverview -> NavEntry(key) {
                    WorkoutOverviewScreen(
                        planId = key.planId,
                        onBack = { backStack.removeLastOrNull() },
                        onStartSession = { start ->
                            backStack.removeLastOrNull()
                            backStack.add(Screen.WorkoutSession(key.planId, start))
                        },
                        onNavigateToExerciseLibrary = { existingExerciseIds, replaceExerciseId ->
                            backStack.add(
                                Screen.ExerciseLibrary(
                                    existingExerciseIds,
                                    replaceExerciseId = replaceExerciseId,
                                ),
                            )
                        },
                        onNavigateToExerciseDetails = { exerciseId ->
                            backStack.add(Screen.ExerciseDetails(exerciseId))
                        },
                    )
                }

                is Screen.EditPlan -> NavEntry(key) {
                    EditPlanScreen(
                        planId = key.planId,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onNavigateToExerciseLibrary = { existingExerciseIds, replaceExerciseId ->
                            backStack.add(
                                Screen.ExerciseLibrary(
                                    existingExerciseIds,
                                    replaceExerciseId = replaceExerciseId,
                                ),
                            )
                        },
                    )
                }

                is Screen.ExerciseDetails -> NavEntry(key) {
                    ExerciseDetailsScreen(
                        exerciseId = key.exerciseId,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onSeeAllHistory = {
                            backStack.add(Screen.ExerciseHistory(key.exerciseId))
                        },
                    )
                }

                is Screen.ExerciseHistory -> NavEntry(key) {
                    ExerciseHistoryScreen(
                        exerciseId = key.exerciseId,
                        onNavigateBack = { backStack.removeLastOrNull() },
                    )
                }

                is Screen.ExerciseLibrary -> NavEntry(key) {
                    val resultBus = LocalResultEventBus.current
                    ExerciseLibraryScreen(
                        existingExerciseIds = key.existingExerciseIds,
                        picker = key.picker,
                        replaceExerciseId = key.replaceExerciseId,
                        onExercisePicked = { exerciseId ->
                            resultBus.sendResult(
                                resultKey = EXERCISE_LIBRARY_RESULT_KEY,
                                result = ExerciseLibraryResult(
                                    exerciseId = exerciseId,
                                    replaceExerciseId = key.replaceExerciseId,
                                ),
                            )
                            backStack.removeLastOrNull()
                        },
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onNavigateToExerciseDetails = { exerciseId ->
                            backStack.add(Screen.ExerciseDetails(exerciseId))
                        },
                    )
                }

                is Screen.WorkoutSession -> NavEntry(key) {
                    WorkoutSessionScreen(
                        key.planId,
                        key.start,
                        onBack = { backStack.removeLastOrNull() },
                        onWorkoutCompleted = { sessionId ->
                            backStack.removeLastOrNull()
                            backStack.add(Screen.WorkoutSummary(sessionId))
                        },
                        onNavigateToExerciseLibrary = { existingExerciseIds, replaceExerciseId ->
                            backStack.add(
                                Screen.ExerciseLibrary(
                                    existingExerciseIds,
                                    replaceExerciseId = replaceExerciseId,
                                ),
                            )
                        },
                        onNavigateToExerciseDetails = { exerciseId ->
                            backStack.add(Screen.ExerciseDetails(exerciseId))
                        },
                    )
                }

                Screen.WeightEntryScreen -> NavEntry(key) {
                    WeightInputScreen { backStack.removeLastOrNull() }
                }

                Screen.OneRmCalculator -> NavEntry(key) {
                    OneRmCalculatorScreen { backStack.removeLastOrNull() }
                }

                Screen.Account -> NavEntry(key) {
                    AccountScreen { backStack.removeLastOrNull() }
                }

                is Screen.WorkoutSummary -> NavEntry(key) {
                    WorkoutSummaryScreen(
                        sessionId = key.sessionId,
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onNavigateToExerciseDetails = { exerciseId ->
                            backStack.add(Screen.ExerciseDetails(exerciseId))
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun OpenFromIntent(
    openSession: OpenSessionRequest,
    openAccount: OpenAccountRequest,
    backStack: BackStack,
) {
    var handledAccountNonce by rememberSaveable { mutableIntStateOf(Int.MIN_VALUE) }
    LaunchedEffect(openSession) {
        when (openSession) {
            OpenSessionRequest.None -> Unit
            is OpenSessionRequest.Open -> openWorkoutSessionIfMissing(backStack, openSession.planId)
        }
    }
    LaunchedEffect(openAccount) {
        when (val decision = accountOpenDecision(openAccount, handledAccountNonce)) {
            AccountOpenDecision.None -> Unit

            is AccountOpenDecision.Open -> {
                showAccount(backStack)
                handledAccountNonce = decision.nonce
            }
        }
    }
}

internal sealed interface AccountOpenDecision {
    data object None : AccountOpenDecision

    data class Open(
        val nonce: Int,
    ) : AccountOpenDecision
}

internal fun accountOpenDecision(
    openAccount: OpenAccountRequest,
    handledNonce: Int,
): AccountOpenDecision = when (openAccount) {
    OpenAccountRequest.None -> AccountOpenDecision.None

    is OpenAccountRequest.Open -> if (openAccount.nonce == handledNonce) {
        AccountOpenDecision.None
    } else {
        AccountOpenDecision.Open(openAccount.nonce)
    }
}

internal fun showAccount(backStack: MutableList<Screen>) {
    val index = backStack.indexOfLast { it == Screen.Account }
    if (index < 0) {
        backStack.add(Screen.Account)
        return
    }
    while (backStack.lastIndex > index) {
        backStack.removeAt(backStack.lastIndex)
    }
}

internal fun openWorkoutSessionIfMissing(backStack: MutableList<Screen>, planId: WorkoutPlanId) {
    val alreadyOpen = backStack.any { screen ->
        screen is Screen.WorkoutSession && screen.planId == planId
    }
    if (!alreadyOpen) {
        backStack.add(Screen.WorkoutSession(planId, StartMode.Resume))
    }
}
