package com.kzhovn.wardrobe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kzhovn.wardrobe.data.Outfit
import com.kzhovn.wardrobe.data.Wear
import com.kzhovn.wardrobe.ui.Label
import com.kzhovn.wardrobe.ui.OutfitEditorScreen
import com.kzhovn.wardrobe.ui.OutfitLogScreen
import com.kzhovn.wardrobe.ui.Palette
import java.time.LocalDate
import java.util.UUID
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
import com.kzhovn.wardrobe.data.deleteGroup
import com.kzhovn.wardrobe.data.renameGroup
import com.kzhovn.wardrobe.data.renameShop
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface Screen {
    data object Log : Screen
    data object List : Screen
    data class Detail(val itemId: String, val back: Screen) : Screen
    data class FillIn(val queue: kotlin.collections.List<String>, val index: Int) : Screen
    /** [isNew]: the outfit doesn't exist yet; saving it also logs it on [date]. */
    data class Editor(val outfit: Outfit, val date: LocalDate, val isNew: Boolean, val back: Screen = Log) : Screen
    data class Full(val wearId: Long) : Screen
    data object Camera : Screen
    /** New items to review: photos (null for one typed by name). */
    data class Review(val photos: kotlin.collections.List<String?>, val index: Int, val typed: String? = null) : Screen
    data class ItemPhoto(val itemId: String, val back: Screen) : Screen
    data object Lists : Screen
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
                    var screen by remember { mutableStateOf<Screen>(Screen.Log) }
                    // The calendar's chosen day, kept while you go into the editor and back.
                    var day by remember { mutableStateOf(LocalDate.now()) }
                    val listState = remember { com.kzhovn.wardrobe.ui.ItemListState() }
                    var adding by remember { mutableStateOf(false) }
                    val scope = rememberCoroutineScope()
                    val save: (Item) -> Unit = { scope.launch { dao.update(it) } }

                    val all = items ?: return@Surface
                    if (all.isEmpty()) { ImportScreen(); return@Surface }
                    val byId = all.associateBy { it.id }
                    val dates = remember(outfits, wears) { wearDates(outfits, wears) }

                    val outfitsById = remember(outfits) { outfits.associateBy { it.id } }

                    when (val s = screen) {
                        Screen.Log, Screen.List -> Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f)) {
                                if (s == Screen.Log) OutfitLogScreen(outfitsById, wears, byId, day, { day = it },
                                    onEdit = { o, d -> screen = Screen.Editor(o, d, isNew = false) },
                                    onNew = { d -> screen = Screen.Editor(Outfit(UUID.randomUUID().toString()), d, isNew = true) },
                                    onWearAgain = { o, d -> scope.launch { dao.insertWear(Wear(outfitId = o.id, date = d.toString())) } },
                                    onRemove = { w -> scope.launch { dao.deleteWear(w) } })
                                else ItemListScreen(listState, all, groups, onOpen = { screen = Screen.Detail(it.id, Screen.List) },
                                    onFillIn = { screen = Screen.FillIn(it.map { i -> i.id }, 0) }, onAdd = { adding = true }, onLists = { screen = Screen.Lists })
                            }
                            if (adding) com.kzhovn.wardrobe.ui.AddMenu(
                                onCamera = { adding = false; screen = Screen.Camera },
                                onGallery = { adding = false; screen = Screen.Review(it, 0) },
                                onName = { adding = false; screen = Screen.Review(listOf(null), 0, typed = it) },
                                onDismiss = { adding = false })
                            BottomBar(s) { screen = it }
                        }
                        is Screen.Editor -> {
                            BackHandler { screen = s.back }
                            // The wear this edit is for, so the editor can open it full screen.
                            val wear = wears.firstOrNull { it.outfitId == s.outfit.id && it.date == s.date.toString() }
                            OutfitEditorScreen(s.outfit, s.date, all, groups, shops,
                                onSave = { o ->
                                    scope.launch {
                                        if (o.items.isNotEmpty() || !s.isNew) dao.saveOutfit(o)
                                        if (s.isNew && o.items.isNotEmpty()) dao.insertWear(Wear(outfitId = o.id, date = s.date.toString()))
                                    }
                                    screen = s.back
                                },
                                onCancel = { screen = s.back },
                                onSaveItem = { scope.launch { dao.insertItems(listOf(it)) } }, onSaveShop = { scope.launch { dao.saveShop(it) } },
                                onFullScreen = wear?.let { w -> { o -> scope.launch { dao.saveOutfit(o) }; screen = Screen.Full(w.id) } })
                        }
                        Screen.Camera -> {
                            BackHandler { screen = Screen.List }
                            com.kzhovn.wardrobe.ui.CameraScreen(single = false, onDone = { screen = Screen.Review(it, 0) }, onCancel = { screen = Screen.List })
                        }
                        is Screen.Review -> {
                            BackHandler { screen = Screen.List }
                            val next = { screen = if (s.index + 1 < s.photos.size) s.copy(index = s.index + 1) else Screen.List }
                            androidx.compose.runtime.key(s.index) {
                                com.kzhovn.wardrobe.ui.ReviewScreen(s.photos[s.index], s.typed, s.index, s.photos.size, all, groups, shops,
                                    onSave = { scope.launch { dao.insertItems(listOf(it)) } }, onSaveShop = { scope.launch { dao.saveShop(it) } },
                                    onNext = next, onCancel = { screen = Screen.List })
                            }
                        }
                        is Screen.ItemPhoto -> {
                            BackHandler { screen = s.back }
                            val item = byId[s.itemId] ?: run { screen = s.back; return@Surface }
                            com.kzhovn.wardrobe.ui.ItemPhotoScreen(item, save) { screen = s.back }
                        }
                        Screen.Lists -> {
                            BackHandler { screen = Screen.List }
                            val db = WardrobeDb.get(this@MainActivity)
                            com.kzhovn.wardrobe.ui.ListsScreen(groups, shops, all, com.kzhovn.wardrobe.ui.ListEdits(
                                saveGroups = { g -> scope.launch { dao.saveGroups(g) } },
                                renameGroup = { g, name -> scope.launch { db.renameGroup(g, name) }; if (listState.group == g.name) listState.group = name },
                                deleteGroup = { g -> scope.launch { db.deleteGroup(g) }; if (listState.group == g.name) listState.group = null },
                                saveShop = { s -> scope.launch { dao.saveShop(s) } },
                                renameShop = { s, name -> scope.launch { db.renameShop(s, name) } },
                                deleteShop = { s -> scope.launch { dao.deleteShop(s) } },
                            ), onBack = { screen = Screen.List })
                        }
                        is Screen.Full -> {
                            BackHandler { screen = Screen.Log }
                            val sorted = remember(wears) { wears.sortedWith(compareBy({ it.date }, { it.id })) }
                            val start = sorted.indexOfFirst { it.id == s.wearId }
                            if (start < 0) { screen = Screen.Log; return@Surface }
                            com.kzhovn.wardrobe.ui.FullScreenCollage(sorted, start, outfitsById, byId,
                                onShowing = { day = LocalDate.parse(it.date); screen = Screen.Full(it.id) }, onClose = { screen = Screen.Log },
                                onEdit = { o, d -> screen = Screen.Editor(o, d, isNew = false, back = s) },
                                onOpenItem = { screen = Screen.Detail(it.id, s) },
                                onSave = { scope.launch { dao.saveOutfit(it) } })
                        }
                        is Screen.Detail -> {
                            BackHandler { screen = s.back }
                            val item = byId[s.itemId] ?: run { screen = Screen.List; return@Surface }
                            ItemDetailScreen(item, all, worn(item, outfits, wears, dates, byId), groups, shops, save,
                                onSaveShop = { scope.launch { dao.saveShop(it) } }, onOpen = { screen = Screen.Detail(it.id, s) },
                                onPhoto = { screen = Screen.ItemPhoto(item.id, s) },
                                onSaveMany = { scope.launch { dao.updateItems(it) } })
                        }
                        is Screen.FillIn -> {
                            BackHandler { screen = Screen.List }
                            val item = s.queue.getOrNull(s.index)?.let(byId::get)
                            if (item == null) screen = Screen.List
                            else FillInScreen(item, all, s.index, s.queue.size, groups, shops, save,
                                onSaveShop = { scope.launch { dao.saveShop(it) } },
                                onNext = { screen = s.copy(index = s.index + 1) }, onDone = { screen = Screen.List },
                                onPhoto = { screen = Screen.ItemPhoto(item.id, s) })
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
        val with = com.kzhovn.wardrobe.model.wornWith(item.id, outfits, wears).mapNotNull { (id, n) -> byId[id]?.let { it to n } }
        return Worn(dates[item.id].orEmpty(), worn.map { it.date to mine.getValue(it.outfitId) }, with)
    }

    @Composable
    private fun BottomBar(current: Screen, onGo: (Screen) -> Unit) {
        Column {
            HorizontalDivider(color = Palette.rule)
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(Screen.Log to "OUTFITS", Screen.List to "ITEMS").forEach { (s, label) ->
                    Text(label, style = Label.copy(fontSize = 11.sp, color = if (current == s) Palette.ink else Palette.mute,
                        fontWeight = if (current == s) FontWeight.SemiBold else FontWeight.Normal),
                        modifier = Modifier.clickable { onGo(s) }.padding(horizontal = 24.dp, vertical = 4.dp))
                }
            }
        }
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
