package com.kzhovn.wardrobe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kzhovn.wardrobe.data.Item
import com.kzhovn.wardrobe.data.WardrobeDb
import com.kzhovn.wardrobe.data.importBundle
import com.kzhovn.wardrobe.model.wearDates
import com.kzhovn.wardrobe.ui.FillInScreen
import com.kzhovn.wardrobe.ui.ItemDetailScreen
import com.kzhovn.wardrobe.ui.ItemListScreen
import com.kzhovn.wardrobe.ui.WardrobeTheme
import com.kzhovn.wardrobe.ui.Worn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface Screen {
    data object List : Screen
    data class Detail(val itemId: String, val back: Screen) : Screen
    data class FillIn(val queue: kotlin.collections.List<String>, val index: Int) : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = WardrobeDb.get(this).dao()
        setContent {
            WardrobeTheme {
                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = Color.White) {
                    val items by dao.items().collectAsState(null)
                    val outfits by dao.outfits().collectAsState(emptyList())
                    val wears by dao.wears().collectAsState(emptyList())
                    val groups by dao.groups().collectAsState(emptyList())
                    val shops by dao.shops().collectAsState(emptyList())
                    var screen by remember { mutableStateOf<Screen>(Screen.List) }
                    val scope = rememberCoroutineScope()
                    val save: (Item) -> Unit = { scope.launch { dao.update(it) } }

                    val all = items ?: return@Surface
                    if (all.isEmpty()) { ImportScreen(); return@Surface }
                    val byId = all.associateBy { it.id }
                    val dates = remember(outfits, wears) { wearDates(outfits, wears) }

                    when (val s = screen) {
                        Screen.List -> ItemListScreen(all, groups, onOpen = { screen = Screen.Detail(it.id, Screen.List) },
                            onFillIn = { screen = Screen.FillIn(it.map { i -> i.id }, 0) })
                        is Screen.Detail -> {
                            BackHandler { screen = s.back }
                            val item = byId[s.itemId] ?: run { screen = Screen.List; return@Surface }
                            ItemDetailScreen(item, worn(item, outfits, wears, dates, byId), groups, shops, save,
                                onSaveShop = { scope.launch { dao.saveShop(it) } }, onOpen = { screen = Screen.Detail(it.id, s) })
                        }
                        is Screen.FillIn -> {
                            BackHandler { screen = Screen.List }
                            val item = s.queue.getOrNull(s.index)?.let(byId::get)
                            if (item == null) screen = Screen.List
                            else FillInScreen(item, s.index, s.queue.size, groups, shops, save,
                                onSaveShop = { scope.launch { dao.saveShop(it) } },
                                onNext = { screen = s.copy(index = s.index + 1) }, onDone = { screen = Screen.List })
                        }
                    }
                }
            }
        }
    }

    private fun worn(item: Item, outfits: List<com.kzhovn.wardrobe.data.Outfit>, wears: List<com.kzhovn.wardrobe.data.Wear>,
                     dates: Map<String, List<String>>, byId: Map<String, Item>): Worn {
        val mine = outfits.filter { o -> o.items.any { it.itemId == item.id } }.associateBy { it.id }
        val worn = wears.filter { it.outfitId in mine }.sortedByDescending { it.date }
        val with = worn.flatMap { w -> mine.getValue(w.outfitId).items.map { it.itemId } }
            .filter { it != item.id }.groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }.mapNotNull { (id, n) -> byId[id]?.let { it to n } }
        return Worn(dates[item.id].orEmpty(), worn.map { it.date to mine.getValue(it.outfitId) }, with)
    }

    /** First run: bring in a bundle (docs/bundle.md). */
    @Composable
    private fun ImportScreen() {
        var message by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            message = "Importing…"
            scope.launch {
                message = runCatching {
                    withContext(Dispatchers.IO) {
                        contentResolver.openInputStream(uri)!!.use { importBundle(it, WardrobeDb.get(this@MainActivity), File(filesDir, "photos")) }
                    }
                }.fold({ "Imported ${it.items.size} items, ${it.outfits.size} outfits." }, { "Import failed: ${it.message}" })
            }
        }
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Wardrobe is empty.")
            Button(onClick = { pick.launch(arrayOf("application/zip", "application/octet-stream")) }) { Text("Import bundle") }
            if (message.isNotEmpty()) Text(message)
        }
    }
}
