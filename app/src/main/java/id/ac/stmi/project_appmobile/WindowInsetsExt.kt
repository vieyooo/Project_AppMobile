package id.ac.stmi.project_appmobile

import android.app.Activity
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import kotlin.math.max

fun Activity.applySystemBarInsets(root: View, header: View? = null) {
    WindowCompat.getInsetsController(window, root).isAppearanceLightStatusBars = true

    val headerPaddingTop = header?.paddingTop ?: 0

    ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())

        if (header != null) {
            header.updatePadding(top = headerPaddingTop + bars.top)
            root.updatePadding(left = bars.left, right = bars.right,
                bottom = max(bars.bottom, ime.bottom))
        } else {
            root.updatePadding(left = bars.left, top = bars.top, right = bars.right,
                bottom = max(bars.bottom, ime.bottom))
        }
        insets
    }
}