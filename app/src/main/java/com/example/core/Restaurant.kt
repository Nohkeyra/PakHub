package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri

/** How to reach the restaurant: `RESTORAN_CONTACT` in `src/constants/contact.ts` of Pu. */
object Restaurant {
    const val PHONE = "+60178582642"
    const val PHONE_SHOWN = "+60 17-858 2642"
    const val WHATSAPP = "60173157721"
    const val ADDRESS = "Unit 3, Level B3, Menara PjH, Jalan P2a, Presint 2, 62100 Putrajaya"
}

/** Opens a chat with the restaurant. False when the phone has nothing for it. */
fun Context.chatWithRestaurant(): Boolean = open(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${Restaurant.WHATSAPP}"))
