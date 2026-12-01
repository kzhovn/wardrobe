package com.kzhovn.wardrobe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kzhovn.wardrobe.data.WardrobeDb
import com.kzhovn.wardrobe.data.importBundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Step 1's only screen: what's on the phone, and importing a bundle. The real screens come in step 2. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = WardrobeDb.get(this)
        val photosDir = File(filesDir, "photos")
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    val items by db.dao().items().collectAsState(emptyList())
                    val outfits by db.dao().outfits().collectAsState(emptyList())
                    val wears by db.dao().wears().collectAsState(emptyList())
                    var message by remember { mutableStateOf("") }
                    val scope = rememberCoroutineScope()
                    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                        if (uri == null) return@rememberLauncherForActivityResult
                        message = "Importing…"
                        scope.launch {
                            message = runCatching {
                                withContext(Dispatchers.IO) {
                                    contentResolver.openInputStream(uri)!!.use { importBundle(it, db, photosDir) }
                                }
                            }.fold({ "Imported ${it.items.size} items, ${it.outfits.size} outfits." }, { "Import failed: ${it.message}" })
                        }
                    }
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Wardrobe", style = MaterialTheme.typography.headlineMedium)
                        Text("${items.size} items · ${outfits.size} outfits · ${wears.size} wears")
                        Button(onClick = { pick.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text("Import bundle") }
                        if (message.isNotEmpty()) Text(message)
                    }
                }
            }
        }
    }
}
