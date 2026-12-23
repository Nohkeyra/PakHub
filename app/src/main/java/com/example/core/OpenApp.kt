package com.example.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Opens another app. False when the phone has none for this. */
fun Context.open(action: String, uri: Uri): Boolean = try {
    startActivity(Intent(action, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
}

/** Opens the dialler with the number filled in; the user makes the call. */
fun Context.dial(contact: String): Boolean =
    open(Intent.ACTION_DIAL, Uri.fromParts("tel", contact.filter { it.isDigit() || it == '+' }, null))
