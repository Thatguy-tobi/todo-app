package com.daily.todo.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import com.daily.todo.R
import com.daily.todo.data.TaskDraft
import com.daily.todo.repository
import com.daily.todo.ui.DailyTheme
import com.daily.todo.ui.TaskDialog
import kotlinx.coroutines.launch

/**
 * Floating "Add activity" dialog opened by the widget's + button.
 * The window is transparent, so only the dialog shows over the home screen.
 */
class AddTaskActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            val color = repository.nextColorIndex()
            setContent {
                DailyTheme {
                    TaskDialog(
                        title = getString(R.string.add_task),
                        confirmLabel = getString(R.string.add),
                        initial = TaskDraft(colorIndex = color),
                        onDismiss = { finish() },
                        onConfirm = { draft ->
                            lifecycleScope.launch {
                                repository.add(draft) // waits for the widget refresh
                                finish()
                            }
                        },
                    )
                }
            }
        }
    }
}
