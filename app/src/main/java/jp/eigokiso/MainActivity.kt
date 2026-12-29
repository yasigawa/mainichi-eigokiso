package jp.eigokiso

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(
                if (dark) darkColorScheme(primary = Color(0xFFFFB68C), onPrimary = Color(0xFF532200), secondaryContainer = Color(0xFF5B4130), onSecondaryContainer = Color(0xFFFFDCC6))
                else lightColorScheme(primary = Color(0xFFA8480A), secondaryContainer = Color(0xFFFFDCC6), onSecondaryContainer = Color(0xFF331200), background = Color(0xFFFFFBF8), surface = Color(0xFFFFFBF8), surfaceVariant = Color(0xFFF3E7DF))
            ) {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding()) {
                        BackHandler(model.screen != Screen.HOME && model.screen != Screen.QUIZ) { model.back() }
                        when (model.screen) {
                            Screen.HOME -> HomeScreen(model)
                            Screen.UNITS -> UnitsScreen(model)
                            Screen.UNIT -> UnitScreen(model)
                            Screen.LESSON -> LessonScreen(model)
                            Screen.REFERENCE -> ReferenceScreen(model)
                            Screen.QUIZ -> QuizScreen(model)
                            Screen.RESULT -> ResultScreen(model)
                            Screen.PRACTICE -> PracticeScreen(model)
                            Screen.RECORD -> RecordScreen(model)
                            Screen.WEAK -> WeakScreen(model)
                            Screen.NOTEBOOK -> NotebookScreen(model)
                            Screen.SETTINGS -> SettingsScreen(model)
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refreshDate()
        model.connectVoice()
    }
}
