package io.github.thomaswening.abendkasse.shell

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import io.github.thomaswening.abendkasse.R

/** The shortcut's name for Android, which never changes, so that one pinned to the home screen keeps working. */
internal const val NEW_INVOICE_SHORTCUT = "new-invoice"

/** Marks an intent of the shortcut. */
private const val NEW_INVOICE_EXTRA = "io.github.thomaswening.abendkasse.NEW_INVOICE"

/**
 * Offers "Neue Rechnung" on a long press of the app icon
 * ([REQ-046](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-046)). Published by the app
 * rather than declared in a file, because a file would have to name the application's ID, which differs between the test
 * build and the release.
 */
internal fun publishNewInvoiceShortcut(context: Context) {
    val label = context.getString(R.string.start_new_invoice)
    val shortcut = ShortcutInfo.Builder(context, NEW_INVOICE_SHORTCUT)
        .setShortLabel(label)
        .setIcon(Icon.createWithResource(context, R.drawable.ic_shortcut_new_invoice))
        .setIntent(newInvoiceIntent(context))
        .build()
    context.getSystemService(ShortcutManager::class.java).dynamicShortcuts = listOf(shortcut)
}

/**
 * Opens the app at a new invoice. Except for the extra it is the intent of the app icon: Android tells the two apart by
 * everything but extras, and would open a second window when the icon is tapped after the shortcut. A window already
 * open is used again, so that nothing being saved is interrupted.
 */
internal fun newInvoiceIntent(context: Context): Intent = Intent(Intent.ACTION_MAIN)
    .addCategory(Intent.CATEGORY_LAUNCHER)
    .setClass(context, MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    .putExtra(NEW_INVOICE_EXTRA, true)

/** Whether the performer tapped the shortcut just now, rather than brought the app back from the recent apps. */
internal fun Intent.asksForNewInvoice(): Boolean =
    getBooleanExtra(NEW_INVOICE_EXTRA, false) && flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
