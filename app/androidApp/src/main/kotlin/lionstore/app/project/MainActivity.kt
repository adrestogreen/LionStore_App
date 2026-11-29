package lionstore.app.project

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import lionstore.app.project.afm.AfmAndroid
import lionstore.app.project.afm.AfmState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // локальне сховище AFM/ящика запчастин (приватна директорія застосунку)
        AfmAndroid.dir = filesDir.absolutePath
        // посилання на активність — для «Назад» у корені (згортання замість закриття)
        AndroidHost.activity = this
        AfmState.init()

        setContent {
            App()
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}