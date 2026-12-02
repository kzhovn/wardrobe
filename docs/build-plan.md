# Wardrobe tracker: build plan

Phone app first (MVP), in steps that each leave something usable on the phone. Requirements:
`docs/requirements.md`.

## Stack

- One Android app module, Kotlin + Jetpack Compose, Room, same conventions as Raspberry. No `:core`/server
  split until a web app exists; keep the rules (slots, layout, completeness, search parsing) in a plain-Kotlin
  package with no Android imports so they can move to a shared module later and are unit-testable on the JVM.
- On-device ML: ML Kit Subject Segmentation (background removal, erase), CameraX (burst capture).
- Photos stored as files; edits stored as settings on top of the original.

## Steps

### 1 · Data model and import
- Room schema for items, photos, groups, outfits, outfit items (slot, stack order, styling, manual position),
  wear entries, shops.
- A bundle format (JSON + photos, written down in `docs/bundle.md`) and an in-app import from it. Export
  (later) will write the same format.
- A one-off converter (script, runs on the desktop) from the OpenWardrobe export to a bundle, following the
  import table. Check: counts match (277 items minus dropped, 100 outfits, 55+ wear entries), spot-check 20
  items by hand.
- Done when: the phone holds all my data. **Done 2026-11-30** (277 items, 100 outfits, 55 wears, 282 photos).

### 2 · Item list and item detail (read-mostly)
- Three-across grid, search box with filters, group switcher, type chips + type sheet.
- Item detail tabs (Details, Worn, Photos), editing every field, completeness and the amber hints, retire.
- Fill in mode.
- Done when: I can browse, search and fix up my imported wardrobe instead of OpenWardrobe. **Built 2026-11-30.**

### 3 · Outfit log and editor
- Calendar with per-day collages (using imported manual positions at first), day switcher, backfill.
- Editor: slot rows, picker (open slots first, groups), replace / add alongside, drag between rows.
- Wear log, times worn, worn with.
- Done when: I log every day in this app. **Built 2026-11-30**; the collage uses imported positions or a simple stand-in
  until step 4.

### 4 · Automatic collage layout
- Port `docs/mockups/layout_prototype.py` to Kotlin (pure functions: items + slots + styling → placements).
- Garment cropping and silhouette profiles computed once per photo and cached.
- Unit tests: the outfits from mockups 05–12 as fixtures, asserting the hard rules (nothing over 80% covered,
  bags not above the shoulders, shoes position by legs length) rather than exact pixels.
- Styling sheet (tucked, buttoned, shawl, pin on); full screen + Adjust (manual overrides on top of auto).
- Done when: new outfits lay themselves out acceptably without touching them. **Built 2026-11-30**: `model/Layout.kt`
  (pure, tested in `LayoutTest`), photo shapes measured on the phone and kept in `metrics.txt`; imported and
  hand-placed outfits keep their positions, kept in a square frame fitted to each box (so a collage
  looks the same in the calendar, the panel and full screen).

### 5 · Adding items
- + menu, CameraX burst, gallery multi-pick, review screen, name parsing (brand list + type words).
- Photo pipeline: background removal, straighten, colour extraction (k-means on the masked pixels → shade +
  colour group), brighten; Adjust photo screen with switches, revert, undo; Erase (tap a subject, brushes).
- Run background removal on the 35 imported photos that still have one.
- Done when: adding a new garment takes a photo and a couple of taps. **Built 2026-11-30**, checked on the phone 2026-12-01: +
  in the item list's header; CameraX burst; review reuses the item's Details (type chips up front); MediaPipe
  interactive segmenter on the CPU (ML Kit crashed natively); photo edits kept as settings on `Photo` over the original. Fill in's photo row removes
  the background in one tap (the imported photos). Type isn't guessed from the photo (no classifier).

### 6 · Insights and polish
- Interchangeable groups, cost per wear, worn-with ranking by lift.
- Groups management, shops (secondhand/new, locations), length triage for the 10 imported garments.
- Visual style pass against mockups 27 and 40; accessibility check (contrast of the quiet amber).
- **Built 2026-12-01** (not yet checked on the phone): lift, cost per wear, ⇄ like this (picked by hand; Room v2), groups &
  shops screen;
  length triage is Fill in's. Contrast check skipped (by request). Visual pass done 2026-12-01 (theme surfaces, silhouettes, item page header).

## Open questions to settle while building

- Colour group boundaries (teal and other borderline shades).
- Material lists per type (fibres; shoes and bags: leather, suede, canvas…).
- Which imported "Fit issues jail" / "Purgatory" items become To do, retired or tags (by hand, step 2).
