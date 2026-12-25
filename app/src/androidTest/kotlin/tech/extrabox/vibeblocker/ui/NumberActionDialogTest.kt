package tech.extrabox.vibeblocker.ui

import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import tech.extrabox.vibeblocker.list.Action

class NumberActionDialogTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val actions = mutableListOf<Action>()
    private var backgroundTaps = 0

    @Before
    fun showHistory() {
        compose.setContent {
            VibeTheme {
                var open by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxSize().blockTouchesWhile { open }) {
                    Box(
                        Modifier.fillMaxSize().testTag("history").clickable {
                            backgroundTaps++
                            open = true
                        },
                    )
                }
                if (open) {
                    NumberActionDialog(
                        number = "+12025550110",
                        title = "Test caller",
                        detail = "Declined",
                        actions = listOf(Action.REJECT, Action.SILENCE),
                        labelFor = { it.name },
                        onAction = { actions.add(it) },
                        onClose = { open = false },
                    )
                }
            }
        }
    }

    private fun openDialog() {
        compose.onNodeWithTag("history").performClick()
        compose.onNode(isDialog()).assertIsDisplayed()
    }

    @Test
    fun secondTapBeforeTheDialogAppearsIsIgnored() {
        // Both taps reach the activity in the same batch, before Compose draws another frame.
        compose.onNodeWithTag("history").performTouchInput {
            click()
            click()
        }
        compose.onNode(isDialog()).assertIsDisplayed()
        assertEquals(1, backgroundTaps)
    }

    @Test
    fun cancelClosesWithoutChangingTheNumber() {
        openDialog()
        val cancel = compose.activity.getString(android.R.string.cancel)
        compose.onNodeWithText(cancel).performClick()
        assertClosed()
        compose.onNodeWithTag("history").performTouchInput { click() }
        compose.onNode(isDialog()).assertIsDisplayed()
        assertEquals(2, backgroundTaps)
    }

    @Test
    fun backClosesOnlyTheDialog() {
        openDialog()
        Espresso.pressBack()
        assertClosed()
    }

    @Test
    fun outsideTapClosesWithoutClickingThrough() {
        openDialog()
        // Send a real window-level tap so Android decides which window receives it.
        val bounds = Rect()
        compose.runOnIdle { compose.activity.window.decorView.getWindowVisibleDisplayFrame(bounds) }
        val time = SystemClock.uptimeMillis()
        val x = bounds.left + 8f
        val y = bounds.centerY().toFloat()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(time, SystemClock.uptimeMillis(), action, x, y, 0)
            instrumentation.sendPointerSync(event)
            event.recycle()
        }
        assertClosed()
    }

    @Test
    fun choosingAnActionClosesAndAppliesItOnce() {
        openDialog()
        compose.onNodeWithText(Action.SILENCE.name).performClick()
        assertClosed(Action.SILENCE)
    }

    private fun assertClosed(vararg expected: Action) {
        compose.onNode(isDialog()).assertDoesNotExist()
        assertEquals(1, backgroundTaps)
        assertEquals(expected.toList(), actions)
    }
}
