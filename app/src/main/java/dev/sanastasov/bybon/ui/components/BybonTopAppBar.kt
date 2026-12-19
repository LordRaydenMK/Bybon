@file:OptIn(ExperimentalMaterial3Api::class)

package dev.sanastasov.bybon.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview

@Composable
fun BybonTopAppBar(
    title: String,
    onBackClicked: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    BybonTopAppBar(
        onBackClicked = onBackClicked,
        modifier = modifier,
        actions = actions,
        title = { Text(title) },
    )
}

@Composable
fun BybonTopAppBar(
    onBackClicked: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    title: @Composable () -> Unit,
) {
    TopAppBar(
        title = title,
        navigationIcon = {
            IconButton(
                onClick = { onBackClicked() },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                )
            }
        },
        actions = actions,
        modifier = modifier,
    )
}

@Preview
@Composable
private fun BybonTopAppBarPreview() {
    BybonTopAppBar("Bybon", {})
}
