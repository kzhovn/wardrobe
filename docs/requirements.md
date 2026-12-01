# Wardrobe tracker: requirements

Personal, single-user wardrobe tracker to replace OpenWardrobe: fewer features and popups, the QoL it lacks,
and my data always exportable. Separate repo, same stack as Raspberry (Kotlin, Room offline-first, Glance widget).

## Scope

**MVP: phone only.** No server, no cloud calls; everything on-device.

**Later:** web app, sync server, cloud vision (items from a selfie), care-label OCR (MVP only if it tests well),
"not worn recently", why-retired stats, To do → Raspberry tasks, packing lists from trips, weather-aware ranking,
outfit planning, **indoor view** of an outfit (coat/jacket, gloves, hat, scarf taken off, layout re-run; mockup 12),
hair styling, **widget** (log today's outfit in one tap), **pattern detection** (solid vs patterned, then which pattern), **tag photos** filling in as much as possible (brand, material, size) and making that easy in
Fill in mode.

## Items

- Add from a **photo** or a **name** ("Madewell jeans": brand + type parsed; no photo → type silhouette).
- Photo pipeline, all on-device and reversible (original always kept, edits stored as settings):
  - background removal (ML Kit Subject Segmentation)
  - straighten: rotate-only (fit the mask's min-area rectangle)
  - optional cleanup: white balance, contrast
- Fields:
  - title, **type** (drives slot), photos (main + extra)
  - **brand**: empty (not entered) / **N/A** (deliberately none) / a name
  - size: free text
  - **colours**: main + additional, each a specific shade (name + hex) and a general group ("Navies and Blues");
    detected from the masked photo, manual override wins. Search "blue" matches the group. Borderline shades
    (teal) go to whichever colour group they're closest to; tune the boundaries later.
  - **materials**: from a per-type list (garments: fibres; jewellery: metals, stones & such like pearl/amber/
    enamel/glass, other), like tags, one or more, each with an optional percentage ("Cotton 55% · Polyester 45%");
    imported primary/secondary become two materials without percentages
  - pattern (solid, floral, stripes…)
  - **origin**: one **where** field: a shop (each shop is marked secondhand or new, so "secondhand" is
    derived, not entered; a shop can carry an optional location, e.g. the Goodwill on Main St, since thrifting is
    hyperlocal), or Gift / Handmade / Inherited / Swapped / Borrowed, or just Secondhand / New when
    the shop isn't known; purchase date (exact, estimated to a month or a year, or a range: "Sep 2024", "2024", "2014–2018"), cost →
    **cost per wear**
  - **weather**: Cold / Hot, blank = any weather (the default); coats and jackets autofill Cold, shorts Hot.
    Search `weather:cold`.
  - **pockets**: good / meh / none / unrated; only on types that can have them
  - tags (free, `key:value` allowed)
  - **notes**: one free field, anything
  - **To do** flag: something to do with it (mend, hem, alter…), details in notes
  - **catch-all**: imported fields we don't model (sleeve length, neckline, style, embellishments, AI notes…),
    shown read-only, editable/deletable
- **Complete** (never mandatory): an item is marked incomplete until each of these has a value (brand and
  material can also be an explicit N/A; length can't, it only appears on types that have one): brand, material,
  colour (autofilled), length (dresses, skirts, pants, coats, jackets, cardigans), photo with background removed.
  **Front** (closes / open; cardigans, jackets, coats, vests) defaults to closes and lives under More.
  Not part of it: pockets, size, source, cost, dates. Shown as a dot; `incomplete` search filter; **Fill in**
  mode steps through incomplete items showing only the missing fields as one-tap chips + N/A.
- Times worn: from wear log + manual increments.
- **Retire** with a reason (holes, don't like, doesn't fit…); retired items kept forever.
- **Groups**: named, overlapping item sets (Main, Formal, Cozy, Outdoor…). New items go in Main.

## Types and slots

- Slots, each holding **one** or **stacking**:
  - one: torso base, torso outer, feet, socks, scarf, ears, head, belt, bag
  - stacks: torso mid, legs, necklace, pin, hands, wrist
- A jacket under a coat is a mid layer. Legs only really stack as leggings/tights under a skirt or dress.
- Whole-body items (dress) take torso base and show faded ("ghost") in legs, so leggings can go under.
- A type lists the slots it may take (button-down: torso base or mid; scarf: scarf, or torso mid/outer as a
  shawl) and its order inside a stack. On adding, an item takes its first allowed open slot.
- Slots never block logging (it's a log: I wore it); a second item in a one-item slot just shows two. They drive
  the editor, collage layout and interchangeable groups. "Also wearing" holds only slotless items.

## Outfit editor (settled in mockup round 4)

- Log is a month calendar; tap any past day to log or backfill it ("+ Log an outfit for <date>", or "Or pick…"
  a recent outfit).
- Editor: collage on top, then slot rows Torso base / mid / outer, Legs, Feet, then a folded Accessories row
  (its item thumbnails, or "none", on the right).
- **Principle: ease of adding, fewest taps.** No hints or controls on filled rows.
- A + only on completely empty rows; tap it (or the row) to pick for that slot. No "can move" hints:
  moving an item = dragging it to another row.
- Tapping an item opens the picker straight away replacing that item; an "Add alongside" toggle at the top
  switches the same picker to adding.
- One "+ Add item" button: picker with search + group chips (Main default); items with an open slot first,
  the rest under "Slot already filled", faded.

## Outfits and wear log

- An outfit: items + optional photos (selfies). Mainly a **log**.
- Wear entries: date + optional time/label; several per day.
- **Collage** laid out automatically by slot, then adjustable (move, scale, rotate, z-order). Rules are in
  mockups 10–12 (rules list in 10; hats: sun hat above the head, others up-right of the outermost layer's
  collar) and `docs/mockups/layout_prototype.py`; in short: photos cropped to the garment;
  sizes from garment **length** in units of a waist-length top; body on the left, layers stepping right and
  down (jackets + coats grouped); shoes mostly overlapping the bottom of the legs (vertical space is at a
  premium); accessories hug the outfit's outline on the right; then scaled to fill the frame.
- Hard rules: nothing drawn transparent; no item more than 80% covered (whatever is on top slides away).
  Overlap is fine. Bags overlap into the collage instead of widening it, and never sit above the shoulders. Same-colour layers step further apart.
- Items need a **length** field for this (tops/outerwear: Crop · Hip · Mid-thigh · Knee · Midi · Ankle;
  layout maps these to drawn length) (imported where OpenWardrobe has it; the 10 garments without one
  — 6 skirts, 3 dresses, 1 jacket — get asked once after import; until then a skirt counts as midi).
- **Styling** per outfit, no dragging: trousers/skirt **tucked** (not / into the top / into top + mid layers),
  drawn over those layers with the belt on the waistband. Also: layer **open / buttoned** (default open; often
  weather-dependent, so never required), **scarf as a shawl**, **pin on a chosen item** (default outermost
  layer), "worn over" = tuck (swim shorts over a one-piece). Sleeves rolled: label only. Hair: later.
  Set at the top of the sheet that opens when you tap the item (same tap as replace), with a live collage;
  only items with something to style show it. "Buttoned" needs the item's **front** field (closes / open,
  no closure type; guessed from the name).
- Item picker shows the **Main** group by default, switchable to any other group.

## Visual style (in progress)

- Ruled out: matching Raspberry's palette, dark mode, calendar tinted by outfit colour.
- **Palette: Teal** (#18636B, fills #E7F2F3, calendar days #F2F8F8, collage background almost white #FBFDFD);
  Highlight: **bright teal #1F8A8A** (selected day, + marks, Add item); main colour **espresso #4A3426** with warm
  fills (#F3EEEA, calendar #F8F5F2, collage #FDFBFA), mockup 27. Add item: no glow.
  Narrow slot-label column.
- **Baseline (mockup 19):** Stitch on pure white (originally indigo #2E4A8B); soft blue fills with rounded corners
  (calendar days, + boxes) like the first design; very pale blue behind the collage; solid hairlines, no dotted
  lines anywhere; selected day outlined in indigo. IBM Plex Mono for dates/labels/buttons, Work Sans for item
  names. Editor keeps one row per slot (cubbies tried in mockups 17–19 and dropped); torso labels on two lines
  ("TORSO", then base / mid / outer slightly smaller) so the label column stays narrow.
- Mannequin for empty outfits: tried (mockup 17), dropped.
- Day under the calendar (mockup 21): no "1 outfit" text; one outfit → a small + to add another that day;
  several → a ‹ 1 / 2 › switcher and the + still beside it (a day can hold any number); the calendar cell
  shows just a tiny + in its corner. Palette options: mockup 22. Torso sub-labels centred under "TORSO".
  Add item floats (rounded, shadow, sentence case) like the very first version.
- Tapping the collage (mockup 20) opens it full screen (swipe between days, items along the bottom) with
  Adjust: drag, pinch, forward/back, Auto layout, undo; the selected garment gets a thin dotted outline.
- Also liked earlier (mockup 15): Lookbook, Rail, Scrapbook, Block.

## Item list (in progress, mockups 28–29)

- One search box that also takes filters; a short row of **type chips** ("All ▾", then a few common types) for
  one-tap filtering; "All ▾" opens a sheet of every type with counts, one per line under stacked headings, packed
  into two columns (mockup 32); group as "MAIN ▾" in the header; incomplete items get a small soft
  **amber dot**. Type sheet (mockup 33): All on its own, then sections whose headings are filters themselves:
  Tops (Shirts, Cardigans, Sweaters), Outerwear (Jackets incl. vests, Coats), Bottoms (Pants, Skirts, Shorts),
  Dresses, Activewear (incl. swimwear), Shoes & socks (Shoes, Socks & tights), Jewellery (Necklaces, Rings,
  Bracelets, Other), Accessories (Scarves, Hair, Hats, Bags, Belts, Gloves). Say "pants", never "trousers".
  The separate Search tab is folded in: the bottom bar is Outfits / Items. Searching narrows in place.
- Layout: **three-across photo grid**; a names-only list (one or two across, mockup 31) kept as a maybe.
- Incomplete dot in lists: tiny (5px), the colour of amber the stone (#C8701B). In forms the missing field itself
  gets the amber: an underline on an empty input, amber borders on its chips (mockup 40, option 2).

## Item detail (mockup 35)

- **Tabs** (direction B): header with photo (Adjust), name, type · brand, times worn and last worn. Tabs:
  - **Details**, in sections: About (type, brand, colours, pattern, material, length, pockets on types that
    have them), Origin (where, when, price + cost per wear, de-emphasised), In your wardrobe (groups, tags,
    To do, notes), Other details (editable chips, "+ Add detail"; kept fields, each only on types it fits: Cut (subtype),
    Sleeves, Neckline, Details (embellishments, several), Fit (pants), Heel (shoes), Style (necklaces); the
    rest of the imported extras are dropped; mockup 43),
    Retire at the bottom. Size and weather under More. A missing field shows amber-outlined chips in its row.
  - Jewellery: material = "looks like" tones (gold-tone, silver-tone, rose-gold-tone, bronze-tone) for when
    the real metal doesn't matter, then metals, stones & such; imported Metal/Stone fill it. Necklaces get
    necklace length (choker, princess, matinee, opera); a **pendant** (necklace style) has no length and a
    Chain field (has one / needs one: worn on a chain item in the outfit). Rings get size. No pattern.
  - **Worn**: wears by month, worn with (from outfits), outfits.
  - **Photos**.
- Photo adjust: before/after, each step a switch (remove background, erase, straighten, brighten/white
  balance, crop), Revert to original, undo; the original is always kept.
- **Erase** (MVP): ML Kit subject segmentation with multiple subjects gives a mask per subject, so a tap
  removes e.g. a dress form; a brush and a restore brush for the rest. Erased pixels become transparent, no
  inpainting.

## Adding an item (mockup 37)

- Way in: + on the item list opens a small menu: Take a photo / From gallery / Just a name (no sub-labels).
- **Burst mode**: several photos in a row (or many from the gallery), reviewed one after another ("1 of 3",
  "Save & next photo").
- Review screen: the photo is processed while you look (background removed, straightened, colours found); type
  guessed, name suggested from type + colour (or kept as typed). Shown up front: type, colour, brand, material,
  length where relevant (amber outline on the empty field or its chips, never required), groups (Main by default, add more), then
  **Origin**: where, when (today
  filled in), price. Under More: front (closes by default), weather (autofilled where the type implies it), size, notes.
- From a name: brand and type parsed (a known-brands/type-words lookup), a silhouette until a photo is added.

## Insights

- Items frequently worn together (co-occurrence, ranked by lift so everyday shoes don't top everything).
- **Interchangeable groups**: same slot + type (+ similar colour), e.g. "any of my 4 jeans".
- Cost per wear.

## Search

One box, text and filters together, Raspberry-style: `black t-shirt`, `warm`, `retired`, `todo`,
`brand:madewell`, `group:cozy`, `pockets:good`. Covers the duplicate check ("do I already own…").

## Export

Zip of JSON + photos, any time. The format is documented, so it's also the backup.

## OpenWardrobe import (one-off)

Data already exported 2026-11-30: `~/Downloads/openwardrobe-export/` (`data.json`, `images/` with every photo
named by its blob path with `/` → `__`). 277 items, 115 outfits, wear history from 2025-12.

| OpenWardrobe | Becomes |
|---|---|
| Category + sub-type (Tops → T-Shirts) | type (mapping table) |
| Title, size, primary/secondary material, pattern | same |
| Brand (incl. "N/A") | brand, N/A kept as N/A |
| Main / Additional colour (group + shade + hex) | colours |
| Source, Secondhand, personal tag `source:X` | where: the shop if tagged (marked secondhand per the flag), else Gift/Handmade/…, else Secondhand/New |
| Purchase price, `costValue`, purchase date | cost, purchase date |
| Personal tag `pockets` | pockets: unrated |
| Personal tags `condition:*`, `needs hemming`, `pilling` | To do flag, tag text as the note |
| Personal tags `high school`, `college` | When as a range: high school 2014–2018, college 2018–2022 |
| Other personal tags, item occasions | tags |
| Seasons | weather: Summer → Hot, Winter → Cold, else blank |
| Condition "Needs Repair" | To do flag (other conditions dropped) |
| Sub-type, sleeve length, neckline, embellishments, fit, heel height, necklace style | Other details (Cut, Sleeves, Neckline, Details, Fit, Heel, Style); embellishment "Pockets" → Pockets |
| Notes (AI-written), product link | catch-all |
| Style, occasions, sleeve type, toe/heel/boot details, design details, condition | dropped (condition "Needs Repair" → To do) |
| Resale value, service history, planned dates | dropped |
| Wardrobes Main, Outdoor, Special purpose, Cozy jail, Fit issues jail, Purgatory | groups (sort Fit issues/Purgatory by hand later) |
| Wardrobe Archive | retired, reason blank |
| `itemWearDates` / `outfitWearDates` | wear log (date only) |
| Outfit collage positions (85 outfits) | manual collage layout |
| Outfit notes (skip "None"), occasions | notes, tags |
| `imageHasBackground: true` (35) | run background removal on import |
| Outfits in group "Suggested" (15, never worn) | dropped |

## Next: mockups

Item list + search, item detail/edit (incl. photo adjust and its undo), add item (photo / name), outfit log +
collage editor, group switcher in the picker, widget. Also the type → slot table.
