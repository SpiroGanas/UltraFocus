package com.spiroganas.whattoignore.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.spiroganas.whattoignore.system.InstalledApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Loads an app's launcher icon off the main thread. Draws nothing if the app is gone. */
@Composable
fun AppIcon(
    packageName: String,
    installedApps: InstalledApps,
) {
    val icon by produceState<ImageBitmap?>(null, packageName) {
        value =
            withContext(Dispatchers.IO) {
                installedApps.icon(packageName)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap()
            }
    }
    icon?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.size(40.dp)) }
}

private const val ICON_PX = 96
