package com.kidplan.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.kidplan.app.ui.KidPlanViewModel
import com.kidplan.app.ui.screens.KidPlanApp
import com.kidplan.app.ui.theme.KidPlanTheme

class MainActivity : ComponentActivity() {

  private val viewModel: KidPlanViewModel by viewModels {
    val app = application as KidPlanApplication
    KidPlanViewModel.Factory(app.repository, app.onDeviceAiEngine)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    handleShareIntent(intent)

    enableEdgeToEdge()
    setContent {
      KidPlanTheme {
        Surface(
          modifier = Modifier.fillMaxSize(),
          color = MaterialTheme.colorScheme.background,
        ) {
          KidPlanApp(viewModel = viewModel)
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleShareIntent(intent)
  }

  private fun handleShareIntent(intent: Intent?) {
    if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return
    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
    val sharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
    if (sharedText.isNotBlank() || sharedSubject.isNotBlank()) {
      viewModel.handleSharedSchoolText(subject = sharedSubject, body = sharedText)
    }
  }
}
