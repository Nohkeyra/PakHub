package com.example.feature.more

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.R
import com.example.core.designsystem.OutlinedButton
import com.example.widget.OrderWidgetReceiver
import com.example.widget.RespondWidgetReceiver
import com.example.widget.SetPriceWidgetReceiver
import com.example.widget.UpcomingOrdersWidgetReceiver

enum class HomeWidget(val receiver: Class<out OrderWidgetReceiver>, @StringRes val title: Int, @DrawableRes val preview: Int) {
    UPCOMING(UpcomingOrdersWidgetReceiver::class.java, R.string.widget_upcoming, R.drawable.widget_preview_upcoming),
    RESPOND(RespondWidgetReceiver::class.java, R.string.widget_respond, R.drawable.widget_preview_respond),
    SET_PRICE(SetPriceWidgetReceiver::class.java, R.string.widget_price, R.drawable.widget_preview_price),
}

/** Puts a widget on the home screen from inside the app. Android itself asks the person to confirm. */
object WidgetPinning {
    /** Not before Android 8, and not every home screen app can do it. */
    fun isAvailable(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    fun request(context: Context, widget: HomeWidget) {
        if (isAvailable(context)) {
            AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, widget.receiver), null, null)
        }
    }

    fun installed(context: Context): Set<HomeWidget> = HomeWidget.entries.filterTo(mutableSetOf()) {
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, it.receiver)).isNotEmpty()
    }
}

/** The widgets of the restaurant. A customer has only one, so that one needs no list. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerSheet(onDismiss: () -> Unit) = ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
) { WidgetPicker() }

@Composable
internal fun WidgetPicker() {
    val context = LocalContext.current
    var installed by remember { mutableStateOf(emptySet<HomeWidget>()) }
    // The person comes back here after Android has placed the widget.
    LifecycleResumeEffect(Unit) {
        installed = WidgetPinning.installed(context)
        onPauseOrDispose {}
    }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            stringResource(R.string.more_widgets),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        HomeWidget.entries.forEach { widget ->
            val name = stringResource(widget.title)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Image(painterResource(widget.preview), contentDescription = null, modifier = Modifier.width(144.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    val action = stringResource(if (widget in installed) R.string.widget_add_again else R.string.widget_add)
                    OutlinedButton(
                        onClick = { WidgetPinning.request(context, widget) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.testTag("widget_add_${widget.name.lowercase()}").semantics { contentDescription = "$action, $name" },
                    ) { Text(action) }
                }
            }
        }
    }
}
