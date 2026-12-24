package com.ridecomp.ui.util

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import com.ridecomp.ui.R

/** Opens a web page; says so when the phone has no app for it, instead of closing the app. */
@Composable
fun rememberLinkOpener(): (String) -> Unit {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    return remember(uriHandler, context) {
        { url ->
            val isOpened = try {
                uriHandler.openUri(url)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: IllegalArgumentException) {
                // What newer Compose versions make of it.
                false
            }
            if (!isOpened) Toast.makeText(context, R.string.link_no_app, Toast.LENGTH_LONG).show()
        }
    }
}
