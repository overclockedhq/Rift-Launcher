package com.overclocked.launcher

import android.content.Intent
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.overclocked.launcher.data.launcherDataStore
import com.overclocked.launcher.ui.screens.LockScreenActivity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Cold start of the home launcher and the lock screen, with empty
 * prefs and with legacy or corrupt stored values.
 *
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w832dp-h468dp-land")
class StartupRegressionTest {
    @Test
    fun applicationStarts() {
        ApplicationProvider.getApplicationContext<RiftApplication>()
    }

    @Test
    fun mainActivityStartsWithEmptyPrefs() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
            }
        }
    }

    @Test
    fun homeIntentStartsWithEmptyPrefs() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
            }
        }
    }

    @Test
    fun lockScreenStartsWithEmptyPrefs() {
        ActivityScenario.launch(LockScreenActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isDestroyed)
            }
        }
    }

    @Test
    fun mainActivityStartsWithLegacyAndCorruptPrefs() {
        seedLegacyPrefs()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
            }
        }
    }

    @Test
    fun homeIntentStartsWithLegacyAndCorruptPrefs() {
        seedLegacyPrefs()
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
            }
        }
    }

    @Test
    fun lockScreenStartsWithLegacyAndCorruptPrefs() {
        seedLegacyPrefs()
        ActivityScenario.launch(LockScreenActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isDestroyed)
            }
        }
    }

    private fun seedLegacyPrefs() {
        val context = ApplicationProvider.getApplicationContext<RiftApplication>()
        runBlocking {
            context.launcherDataStore.edit { prefs ->
                prefs[stringPreferencesKey("finished_play_sessions_json")] = "{not-json"
                prefs[stringPreferencesKey("battery_samples_json")] = "nope"
                prefs[stringPreferencesKey("lock_screen_widgets_json")] = "[{\"id\":"
                prefs[stringPreferencesKey("all_games_library_view")] = "carousel"
                // A wrong stored type must fall back instead of throwing.
                prefs[stringPreferencesKey("lock_screen_privacy")] = "yes"
                prefs[booleanPreferencesKey("lock_screen_enabled")] = true
                prefs[stringPreferencesKey("home_widgets_json")] = "[]"
            }
        }
    }
}
