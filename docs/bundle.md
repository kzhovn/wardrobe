# Bundle format

A zip with:

- `bundle.json`: `{"version": 1, "items": [...], "outfits": [...], "wears": [...], "shops": [...], "groups": [...]}`
- `photos/<file>`: every file an item's `photos[].file` names, as is (no extension needed).

The objects are the Room entities in `app/src/main/java/com/kzhovn/wardrobe/data/Entities.kt`, serialized with
kotlinx.serialization: field names and meanings are documented there. Fields left out take their defaults;
unknown fields are ignored. Slot names are `com.kzhovn.wardrobe.model.Slot` values, item types are keys of
`Types`.

Import (`data/BundleImport.kt`) only fills an empty wardrobe and refuses if any photo is missing. Export (later)
will write the same format.

`tools/openwardrobe_to_bundle.py` makes a bundle from an OpenWardrobe export.
