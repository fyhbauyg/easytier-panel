package com.congge.easytierpanel

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.congge.easytierpanel.ui.PanelRoute
import com.congge.easytierpanel.ui.PanelViewModel
import com.congge.easytierpanel.ui.theme.EasyTierPanelTheme

class MainActivity : ComponentActivity() {
    private val viewModel: PanelViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            EasyTierPanelTheme {
                PanelRoute(viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForeground()
    }

    override fun onStop() {
        viewModel.onBackground()
        super.onStop()
    }
}
