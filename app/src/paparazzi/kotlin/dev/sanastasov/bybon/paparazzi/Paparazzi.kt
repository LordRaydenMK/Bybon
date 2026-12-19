package dev.sanastasov.bybon.paparazzi

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import app.cash.paparazzi.Paparazzi
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.test.FakeImageLoaderEngine
import dev.sanastasov.bybon.ui.LocalSkipChartAnimation
import dev.sanastasov.bybon.ui.theme.BybonTheme

fun Paparazzi.bybonSnapshot(
    name: String? = null,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
): Unit = snapshot(name) {
    val backDispatcher = remember { SnapshotOnBackPressedDispatcherOwner() }
    CompositionLocalProvider(
        LocalSkipChartAnimation provides true,
        LocalOnBackPressedDispatcherOwner provides backDispatcher,
    ) {
        BybonTheme(darkTheme = darkTheme, dynamicColor = false) {
            content()
        }
    }
}

@OptIn(DelicateCoilApi::class)
fun Paparazzi.installFakeCoil(engine: FakeImageLoaderEngine): Unit {
    SingletonImageLoader.setUnsafe(
        ImageLoader.Builder(context)
            .components { add(engine) }
            .build(),
    )
}

private class SnapshotOnBackPressedDispatcherOwner : OnBackPressedDispatcherOwner {
    override val lifecycle: Lifecycle = LifecycleRegistry(this).also { registry ->
        registry.currentState = Lifecycle.State.RESUMED
    }
    override val onBackPressedDispatcher: OnBackPressedDispatcher = OnBackPressedDispatcher()
}
