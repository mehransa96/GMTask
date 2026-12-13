package com.example.widget

import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.R
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetRemoteViewsTest {
    @Test fun launcherCanInflateBothWidgetLayouts() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.runOnMainSync {
            val parent = FrameLayout(context)
            val header = RemoteViews(context.packageName, R.layout.widget_today_tasks).apply(context, parent)
            val item = RemoteViews(context.packageName, R.layout.widget_task_item).apply(context, parent)
            val target = 48 * context.resources.displayMetrics.density
            for (button in listOf(
                header.findViewById<View>(R.id.btn_widget_refresh),
                header.findViewById<View>(R.id.btn_widget_add_task),
                item.findViewById<View>(R.id.btn_widget_toggle_task)
            )) {
                assertTrue(button.layoutParams.width >= target - 0.5f)
                assertTrue(button.layoutParams.height >= target - 0.5f)
                assertTrue(!button.contentDescription.isNullOrBlank())
            }
        }
    }
}
