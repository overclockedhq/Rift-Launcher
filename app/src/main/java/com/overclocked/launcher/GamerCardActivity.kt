package com.overclocked.launcher

import android.graphics.Color as AColor
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.overclocked.launcher.controlcenter.CcPanelState
import com.overclocked.launcher.controlcenter.StickNavEffect
import com.overclocked.launcher.data.GamerCardStore
import com.overclocked.launcher.data.LauncherRepository
import com.overclocked.launcher.ui.components.GamerCardExpanded

/**
 * Full Gamer Card window used when Control Center is an overlay and
 * cannot host the photo picker itself. Also handles a pick-only extra
 * so an already open card can replace the avatar.
 */
class GamerCardActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(AColor.TRANSPARENT))
        runCatching { GamerCardStore.init(applicationContext) }
        runCatching { com.overclocked.launcher.data.Ochq.init(applicationContext) }
        val pickOnly = intent?.getBooleanExtra(EXTRA_PICK_AVATAR, false) == true
        if (!pickOnly) CcPanelState.gamerCardOpen = true
        setContent {
            StickNavEffect()
            val repo = androidx.compose.runtime.remember { LauncherRepository(applicationContext) }
            val accentArgb by repo.accentArgb.collectAsState(initial = 0xFFE05A4E.toInt())
            val accent = Color(accentArgb)
            if (pickOnly) {
                val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                    saveAndFinish(uri)
                }
                val fallbackPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                    saveAndFinish(uri)
                }
                LaunchedEffect(Unit) {
                    val pick = ActivityResultContracts.PickVisualMedia.isPhotoPickerAvailable(this@GamerCardActivity)
                    if (pick) {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    } else {
                        fallbackPicker.launch("image/*")
                    }
                }
                Box(Modifier.fillMaxSize())
            } else {
                GamerCardExpanded(accent = accent, onClose = {
                    CcPanelState.gamerCardOpen = false
                    finish()
                })
            }
        }
    }

    private fun saveAndFinish(uri: Uri?) {
        if (uri != null) {
            Thread {
                GamerCardStore.saveAvatar(applicationContext, uri)
                runOnUiThread { finish() }
            }.start()
        } else {
            finish()
        }
    }

    override fun onDestroy() {
        if (intent?.getBooleanExtra(EXTRA_PICK_AVATAR, false) != true) {
            CcPanelState.gamerCardOpen = false
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PICK_AVATAR = "com.overclocked.launcher.PICK_GAMER_CARD_AVATAR"
    }
}
