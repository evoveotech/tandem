package com.evoveo.bridge.complication

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceService.ComplicationRequestListener
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import com.evoveo.bridge.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Base for Bridge complication providers. Requests are answered off the main
 * thread; [buildData] returns null when the underlying data isn't available yet.
 */
abstract class BridgeComplicationService : ComplicationDataSourceService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    protected abstract suspend fun buildData(type: ComplicationType): ComplicationData?

    /** Synchronous preview for the face editor; subclasses may return null. */
    protected open fun preview(type: ComplicationType): ComplicationData? = null

    override fun onComplicationRequest(request: ComplicationRequest, listener: ComplicationRequestListener) {
        val type = request.complicationType
        scope.launch {
            listener.onComplicationData(
                try {
                    buildData(type)
                } catch (t: Throwable) {
                    null
                }
            )
        }
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        try {
            preview(type)
        } catch (t: Throwable) {
            null
        }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /** Tap → Bridge app so the owner can open settings/status. */
    protected fun tapIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        javaClass.name.hashCode(),
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    protected fun requestUpdate() {
        ComplicationDataSourceUpdateRequester
            .create(this, ComponentName(this, javaClass))
            .requestUpdate()
    }
}

internal fun plainText(s: CharSequence): PlainComplicationText =
    PlainComplicationText.Builder(s).build()
