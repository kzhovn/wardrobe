package com.kzhovn.wardrobe.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.first

// Renaming or deleting a group or shop reaches every item that names it, in one transaction.

suspend fun WardrobeDb.renameGroup(group: Group, name: String) = withTransaction {
    val dao = dao()
    dao.saveGroups(listOf(group.copy(name = name))); dao.deleteGroup(group)
    dao.updateItems(dao.items().first().filter { group.name in it.groups }.map { i -> i.copy(groups = i.groups.map { if (it == group.name) name else it }) })
}

suspend fun WardrobeDb.deleteGroup(group: Group) = withTransaction {
    val dao = dao()
    dao.deleteGroup(group)
    dao.updateItems(dao.items().first().filter { group.name in it.groups }.map { it.copy(groups = it.groups - group.name) })
}

/** The items keep the old name as where they're from only when deleted; a rename follows through. */
suspend fun WardrobeDb.renameShop(shop: Shop, name: String) = withTransaction {
    val dao = dao()
    dao.saveShop(shop.copy(name = name)); dao.deleteShop(shop)
    dao.updateItems(dao.items().first().filter { it.where == shop.name }.map { it.copy(where = name) })
}
