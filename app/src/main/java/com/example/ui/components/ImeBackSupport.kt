package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.view.ViewTreeObserver
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Tracks when the soft keyboard was last visible across both Activity and Dialog/BottomSheet
 * windows so a Back press that races with the IME hide animation is swallowed cleanly instead
 * of falling through to sheet/screen/tab navigation.
 */
private object ImeVisibilityTracker {
    const val HIDE_GRACE_WINDOW_MS = 450L

    @Volatile
    private var lastVisibleElapsedMs: Long = 0L

    fun markVisible() {
        lastVisibleElapsedMs = SystemClock.elapsedRealtime()
    }

    fun wasRecentlyVisible(windowMs: Long = HIDE_GRACE_WINDOW_MS): Boolean {
        val last = lastVisibleElapsedMs
        return last > 0L && (SystemClock.elapsedRealtime() - last) <= windowMs
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun isSingleViewImeVisible(view: View): Boolean {
    val rootInsets = ViewCompat.getRootWindowInsets(view)
    if (rootInsets?.isVisible(WindowInsetsCompat.Type.ime()) == true) return true
    val rect = Rect()
    view.getWindowVisibleDisplayFrame(rect)
    val rootHeight = view.rootView?.height ?: 0
    return rootHeight > 0 && (rootHeight - rect.bottom) > (rootHeight * 0.14f)
}

fun isSoftKeyboardVisible(view: View): Boolean {
    if (isSingleViewImeVisible(view)) {
        ImeVisibilityTracker.markVisible()
        return true
    }
    val activityDecor = view.context.findActivity()?.window?.decorView
    if (activityDecor != null && activityDecor !== view && isSingleViewImeVisible(activityDecor)) {
        ImeVisibilityTracker.markVisible()
        return true
    }
    return false
}

fun dismissImeAndFocus(
    view: View,
    keyboardController: SoftwareKeyboardController?,
    focusManager: FocusManager
) {
    // Keep the grace window active during the keyboard hide animation so bounced/queued Back
    // events never fall through to dismissing the sheet or leaving the current screen.
    ImeVisibilityTracker.markVisible()
    keyboardController?.hide()
    val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.hideSoftInputFromWindow(view.windowToken, 0)
    imm?.hideSoftInputFromWindow(view.rootView?.windowToken, 0)
    view.context.findActivity()?.window?.decorView?.windowToken?.let { token ->
        imm?.hideSoftInputFromWindow(token, 0)
    }
    focusManager.clearFocus(force = true)
}

@Composable
fun rememberIsImeVisible(): Boolean {
    val density = LocalDensity.current
    val view = LocalView.current
    val composeImeOpen = WindowInsets.ime.getBottom(density) > 0
    var viewImeOpen by remember(view) { mutableStateOf(isSoftKeyboardVisible(view)) }

    LaunchedEffect(composeImeOpen, viewImeOpen) {
        if (composeImeOpen || viewImeOpen) {
            ImeVisibilityTracker.markVisible()
        }
    }

    DisposableEffect(view) {
        val activityDecor = view.context.findActivity()?.window?.decorView
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            val visible = isSoftKeyboardVisible(view)
            if (visible) {
                ImeVisibilityTracker.markVisible()
            } else if (viewImeOpen) {
                // Record the exact moment IME started closing so Back presses racing the hide
                // animation are still treated as keyboard dismissal.
                ImeVisibilityTracker.markVisible()
            }
            if (visible != viewImeOpen) {
                viewImeOpen = visible
            }
        }
        view.viewTreeObserver.addOnGlobalLayoutListener(listener)
        if (activityDecor != null && activityDecor.viewTreeObserver !== view.viewTreeObserver) {
            activityDecor.viewTreeObserver.addOnGlobalLayoutListener(listener)
        }
        onDispose {
            view.viewTreeObserver.removeOnGlobalLayoutListener(listener)
            if (activityDecor != null && activityDecor.viewTreeObserver !== view.viewTreeObserver) {
                activityDecor.viewTreeObserver.removeOnGlobalLayoutListener(listener)
            }
        }
    }

    return composeImeOpen || viewImeOpen
}

@Composable
fun ImeAwareBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit
) {
    val view = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val imeVisible = rememberIsImeVisible()

    BackHandler(enabled = enabled) {
        if (imeVisible || isSoftKeyboardVisible(view) || ImeVisibilityTracker.wasRecentlyVisible()) {
            dismissImeAndFocus(view, keyboardController, focusManager)
        } else {
            onBack()
        }
    }
}

@Composable
private fun rememberImeOrGracePeriod(): Boolean {
    val imeVisible = rememberIsImeVisible()
    var inGracePeriod by remember { mutableStateOf(false) }

    LaunchedEffect(imeVisible) {
        if (imeVisible) {
            inGracePeriod = true
        } else if (inGracePeriod) {
            delay(ImeVisibilityTracker.HIDE_GRACE_WINDOW_MS)
            inGracePeriod = false
        }
    }

    return imeVisible || inGracePeriod
}

@Composable
fun ImeDismissOnBackEffect() {
    val view = LocalView.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val shouldIntercept = rememberImeOrGracePeriod()

    BackHandler(enabled = shouldIntercept) {
        dismissImeAndFocus(view, keyboardController, focusManager)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun imeAwareModalSheetProperties(): ModalBottomSheetProperties {
    val view = LocalView.current
    val imeOrGrace = rememberImeOrGracePeriod()
    val blockDismiss = imeOrGrace || isSoftKeyboardVisible(view)
    return ModalBottomSheetProperties(shouldDismissOnBackPress = !blockDismiss)
}

/**
 * Use together with [ModalSheetImeBackHandler] inside the ModalBottomSheet content lambda so Back
 * is always evaluated in the sheet's own Dialog window: first Back closes the soft keyboard,
 * second Back closes only the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
fun nonDismissingModalSheetProperties(): ModalBottomSheetProperties =
    ModalBottomSheetProperties(shouldDismissOnBackPress = false)

@Composable
fun ModalSheetImeBackHandler(onDismiss: () -> Unit) {
    ImeAwareBackHandler(enabled = true, onBack = onDismiss)
}

@Composable
fun imeAwareDialogProperties(
    usePlatformDefaultWidth: Boolean = true,
    decorFitsSystemWindows: Boolean = true
): DialogProperties {
    val view = LocalView.current
    val imeOrGrace = rememberImeOrGracePeriod()
    val blockDismiss = imeOrGrace || isSoftKeyboardVisible(view)
    return DialogProperties(
        dismissOnBackPress = !blockDismiss,
        usePlatformDefaultWidth = usePlatformDefaultWidth,
        decorFitsSystemWindows = decorFitsSystemWindows
    )
}

