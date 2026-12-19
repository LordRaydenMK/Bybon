package dev.sanastasov.bybon.workout.ui

import android.text.InputType
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.InterceptPlatformTextInput

@Composable
internal fun SignedDecimalInput(content: @Composable () -> Unit) {
    InterceptPlatformTextInput(
        interceptor = { request, nextHandler ->
            nextHandler.startInputMethod { outAttributes ->
                val connection = request.createInputConnection(outAttributes)
                outAttributes.inputType = InputType.TYPE_CLASS_NUMBER or
                    InputType.TYPE_NUMBER_FLAG_DECIMAL or
                    InputType.TYPE_NUMBER_FLAG_SIGNED
                connection
            }
        },
        content = content,
    )
}
