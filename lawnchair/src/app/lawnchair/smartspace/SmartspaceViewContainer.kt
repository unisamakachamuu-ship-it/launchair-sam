package app.lawnchair.smartspace

import android.content.Context
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import app.lawnchair.LawnchairLauncher
import app.lawnchair.dynamicisland.DynamicIslandController
import app.lawnchair.launcher
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.ui.preferences.PreferenceActivity
import app.lawnchair.ui.preferences.navigation.Smartspace
import app.lawnchair.ui.theme.LawnchairTheme
import com.android.launcher3.CheckLongPressHelper
import com.android.launcher3.InvariantDeviceProfile
import com.android.launcher3.R
import com.android.launcher3.logging.StatsLogManager
import com.android.launcher3.views.OptionsPopupView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmartspaceViewContainer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    private val previewMode: Boolean = false,
) : FrameLayout(context, attrs) {

    private val longPressHelper = CheckLongPressHelper(this) { performLongClick() }
    private val smartspaceView: BcSmartspaceView
    private val interactiveComposeView: ComposeView
    private val prefs2 = PreferenceManager2.getInstance(context)
    private val controller = DynamicIslandController.getInstance(context)
    private val viewScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var modeCollectJob: Job? = null
    private var useInteractiveMode = false

    init {
        val inflater = LayoutInflater.from(context)
        smartspaceView = inflater.inflate(R.layout.smartspace_enhanced, this, false) as BcSmartspaceView
        smartspaceView.previewMode = previewMode
        val dp = InvariantDeviceProfile.INSTANCE.get(context).getDeviceProfile(context)
        val leftPadding = dp.widgetPadding.left
        val rightPadding = dp.widgetPadding.right
        clipChildren = false
        clipToPadding = false
        smartspaceView.setPadding(leftPadding, 0, rightPadding, 0)
        setOnLongClickListener {
            openOptions()
            true
        }
        addView(smartspaceView)

        interactiveComposeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setPadding(leftPadding, 0, rightPadding, 0)
            clipChildren = false
            clipToPadding = false
            visibility = View.GONE
            setContent {
                LawnchairTheme {
                    InteractiveSmartspaceView(
                        controller = controller,
                        previewMode = previewMode,
                        onOpenOptions = { openOptions() },
                    )
                }
            }
        }
        addView(
            interactiveComposeView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        modeCollectJob?.cancel()
        modeCollectJob = viewScope.launch {
            prefs2.smartspaceInteractiveBeta.get().collect { enabled ->
                useInteractiveMode = enabled
                smartspaceView.visibility = if (enabled) View.GONE else View.VISIBLE
                interactiveComposeView.visibility = if (enabled) View.VISIBLE else View.GONE
            }
        }
    }

    override fun onDetachedFromWindow() {
        modeCollectJob?.cancel()
        modeCollectJob = null
        super.onDetachedFromWindow()
    }

    private fun openOptions() {
        if (previewMode) return

        val launcher = context.launcher
        val pos = Rect()
        launcher.dragLayer.getDescendantRectRelativeToSelf(this, pos)
        OptionsPopupView.show<LawnchairLauncher>(launcher, RectF(pos), listOf(getCustomizeOption()), true)
    }

    private fun getCustomizeOption() = OptionsPopupView.OptionItem(
        context,
        R.string.action_customize,
        R.drawable.ic_setting,
        StatsLogManager.LauncherEvent.IGNORE,
    ) {
        context.startActivity(PreferenceActivity.createIntent(context, Smartspace))
        true
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (useInteractiveMode) return false
        longPressHelper.onTouchEvent(ev)
        return longPressHelper.hasPerformedLongPress()
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (useInteractiveMode) return super.onTouchEvent(ev)
        longPressHelper.onTouchEvent(ev)
        return true
    }

    override fun cancelLongPress() {
        super.cancelLongPress()
        longPressHelper.cancelLongPress()
    }
}
