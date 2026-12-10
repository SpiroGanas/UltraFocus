package com.spiroganas.whattoignore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.spiroganas.whattoignore.ui.WhatToIgnoreNavHost
import com.spiroganas.whattoignore.ui.theme.WhatToIgnoreTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            WhatToIgnoreTheme {
                WhatToIgnoreNavHost(container = (application as WhatToIgnoreApp).container)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as WhatToIgnoreApp).container.sweepNow()
    }
}
