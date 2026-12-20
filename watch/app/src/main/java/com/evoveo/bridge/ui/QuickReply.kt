package com.evoveo.bridge.ui

/** Which apps support a watch-initiated reply, and with what. */
object QuickReply {

    /** Messaging channel the iOS side can relay through Shortcuts. */
    fun channelFor(appId: String?): String? = when (appId) {
        "com.apple.MobileSMS", "com.apple.Messages" -> "sms"
        "net.whatsapp.WhatsApp", "net.whatsapp.WhatsAppSMB" -> "whatsapp"
        else -> null
    }

    val canned = listOf(
        "OK", "On my way", "Call you back", "Can't talk now",
        "Yes", "No", "Thanks", "Be right there"
    )
}
