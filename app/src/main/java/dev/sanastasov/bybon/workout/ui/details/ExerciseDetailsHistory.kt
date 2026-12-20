package dev.sanastasov.bybon.workout.ui.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.ui.MISSING_LOAD_LABEL
import dev.sanastasov.bybon.workout.ui.formatLoadedSet
import dev.sanastasov.bybon.workout.ui.oneRmChangeColor
import dev.sanastasov.bybon.workout.ui.toLabel

internal fun LazyListScope.detailsPersonalRecord(personalRecord: PersonalRecordUi) {
    item(key = "personal-record") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Personal record",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Estimated 1RM",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    personalRecordOneRmLabel(personalRecord),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                )
                Text(
                    personalRecord.dateLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

internal fun LazyListScope.detailsOneRmTrend(
    points: List<ExerciseOneRmPointUi>,
    personalRecordOneRm: Weight?,
) {
    require(points.isNotEmpty()) { "1RM trend requires at least one point" }
    item(key = "one-rm-trend") {
        ExerciseOneRmTrendCard(points, personalRecordOneRm)
    }
}

internal fun LazyListScope.detailsRecentSessions(
    sessions: List<ExerciseDetailsSessionUi>,
    onSeeAll: () -> Unit,
) {
    item(key = "recent-history") {
        DetailsSection(RECENT_SESSIONS_TITLE) {
            if (sessions.isEmpty()) {
                Text(
                    EMPTY_RECENT_SESSIONS_MESSAGE,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    sessions.forEach { session ->
                        RecentSessionBlock(session)
                    }
                }
            }
            if (showsSeeAllHistory(sessions)) {
                TextButton(onSeeAll) {
                    Text(SEE_ALL_HISTORY_LABEL)
                }
            }
        }
    }
}

@Composable
internal fun RecentSessionBlock(session: ExerciseDetailsSessionUi) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(session.planName, style = MaterialTheme.typography.titleSmall)
        Text(
            session.dateLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (session.sets.isNotEmpty()) {
            RecentSetsHeader()
        }
        session.sets.forEach { set ->
            RecentSetRow(set)
        }
    }
}

private val OneRmColumnMinWidth = 112.dp
private val ChangeColumnMinWidth = 88.dp

@Composable
private fun RecentSetsHeader() {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "kg x reps",
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Text(
            "e1RM",
            Modifier.widthIn(min = OneRmColumnMinWidth),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
        Text(
            "Δ 1RM",
            Modifier.widthIn(min = ChangeColumnMinWidth),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

@Composable
private fun RecentSetRow(set: ExerciseDetailsSetUi) {
    val load = historySetLoadLabel(set)
    val oneRm = historySetOneRmLabel(set)
    val change = historySetChangeLabel(set)
    Row(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = historySetContentDescription(set) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            load,
            Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            oneRm,
            Modifier.widthIn(min = OneRmColumnMinWidth),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.End,
        )
        Text(
            change,
            Modifier.widthIn(min = ChangeColumnMinWidth),
            color = set.oneRmChange.oneRmChangeColor(
                unchanged = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.End,
        )
    }
}

internal fun historySetLoadLabel(set: ExerciseDetailsSetUi): String =
    "${set.number}. ${formatLoadedSet(set.weightKg, set.reps)}"

internal fun historySetOneRmLabel(set: ExerciseDetailsSetUi): String =
    set.oneRm?.let { "${it.kilograms} kg 1RM" } ?: MISSING_LOAD_LABEL

internal fun historySetChangeLabel(set: ExerciseDetailsSetUi): String =
    set.oneRmChange?.toLabel() ?: MISSING_LOAD_LABEL

internal fun historySetContentDescription(set: ExerciseDetailsSetUi): String =
    "${historySetLoadLabel(set)}, ${historySetOneRmLabel(set)}, ${historySetChangeLabel(set)}"

internal fun personalRecordOneRmLabel(personalRecord: PersonalRecordUi): String {
    val load = formatLoadedSet(personalRecord.weightKg, personalRecord.reps)
    return "${personalRecord.oneRm.kilograms} kg · $load"
}
