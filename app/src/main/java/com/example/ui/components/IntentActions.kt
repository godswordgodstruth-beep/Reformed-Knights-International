package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.OrgContent

object IntentActions {
    fun emailLeadership(
        context: Context,
        subject: String = "Reformed Knights Inquiry",
        onError: (String) -> Unit,
    ) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${OrgContent.CONTACT_EMAIL}")
            putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            onError("No email app found. Email us at ${OrgContent.CONTACT_EMAIL}")
        }
    }

    fun textLeadership(
        context: Context,
        onError: (String) -> Unit,
    ) {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${OrgContent.CONTACT_PHONE_RAW}")
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            onError("No messaging app found. Text us at ${OrgContent.CONTACT_PHONE_DISPLAY}")
        }
    }

    fun openWebsite(
        context: Context,
        onError: (String) -> Unit,
    ) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(OrgContent.OFFICIAL_WEBSITE_URL))
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            onError("No browser found to open ${OrgContent.OFFICIAL_WEBSITE_DISPLAY}")
        }
    }

    fun shareText(
        context: Context,
        text: String,
        chooserTitle: String = "Share",
        onError: (String) -> Unit,
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        } catch (_: ActivityNotFoundException) {
            onError("No sharing app available on this device.")
        }
    }
}
