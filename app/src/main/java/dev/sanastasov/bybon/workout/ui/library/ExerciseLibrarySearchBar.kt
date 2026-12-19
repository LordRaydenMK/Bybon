package dev.sanastasov.bybon.workout.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import dev.sanastasov.bybon.ui.components.BybonTopAppBar

@Composable
internal fun ExerciseLibraryTopBar(
    state: ExerciseLibraryUiState,
    onAction: (ExerciseLibraryAction) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val search = state.search
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(search is ExerciseLibrarySearch.Open) {
        if (search is ExerciseLibrarySearch.Open) {
            focusRequester.requestFocus()
        } else {
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }
    BackHandler(enabled = search is ExerciseLibrarySearch.Open) {
        onAction(ExerciseLibraryAction.OnCloseSearch)
    }
    val onBack = {
        if (search is ExerciseLibrarySearch.Open) {
            onAction(ExerciseLibraryAction.OnCloseSearch)
        } else {
            onNavigateBack()
        }
    }
    BybonTopAppBar(
        onBackClicked = onBack,
        actions = {
            if (search is ExerciseLibrarySearch.Open) {
                IconButton(onClick = { onAction(ExerciseLibraryAction.OnCloseSearch) }) {
                    Icon(Icons.Filled.Close, "Close search")
                }
            } else {
                IconButton(onClick = { onAction(ExerciseLibraryAction.OnOpenSearch) }) {
                    Icon(Icons.Filled.Search, "Search exercises")
                }
            }
        },
    ) {
        if (search is ExerciseLibrarySearch.Open) {
            ExerciseSearchField(
                query = search.query,
                focusRequester = focusRequester,
                onQueryChange = { onAction(ExerciseLibraryAction.OnSearchQueryChanged(it)) },
            )
        } else {
            Text("Exercise Library")
        }
    }
}

@Composable
private fun ExerciseSearchField(
    query: String,
    focusRequester: FocusRequester,
    onQueryChange: (String) -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .semantics { contentDescription = "Search exercises" },
        placeholder = { Text("Search exercises") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
    )
}
