# Wardrobe tracker: requirements

Personal, single-user wardrobe tracker to replace OpenWardrobe: fewer features and popups, the QoL it lacks,
and my data always exportable. Separate repo, same stack as Raspberry (Kotlin, Compose, Room, offline-first).
Build order: `docs/build-plan.md`. Mockups: `docs/mockups/` (numbers below refer to them).

**Principle: ease of adding, fewest taps.** Nothing is ever mandatory; "incomplete" is a hint, not a gate.

## Scope

**MVP: phone only.** No server, no cloud calls; everything on-device.

**Later:** export (zip of JSON + photos, in the import bundle's format), web app, sync server, widget (log today's outfit in one tap), cloud vision (items from a selfie),
tag photos filling in brand/material/size (and making that easy in Fill in mode), pattern detection (solid vs
patterned, then which pattern), "not worn recently", why-retired stats, To do → Raspberry tasks, packing lists
from trips, weather-aware ranking, outfit planning, indoor view of an outfit (coat, gloves, hat, scarf taken
off, layout re-run; 12), Cut (a good way to do subtypes), neckline, necklace fields (style, length, pendants
that need a chain), hair styling, names-only item list (31) as an alternative layout.

## Items

### Fields

| Section | Field | Notes |
|---|---|---|
| — | name | suggested from type + colour, or kept as typed |
| — | photos | main + extra; original always kept, edits are settings (see Photos) |
| About | **type** | see `Types and slots`; drives slot, which fields apply, material list |
| About | **brand** | empty (not entered) / **N/A** (deliberately none) / a name |
| About | **colours** | main + additional; each a shade (name + hex) and a colour group ("Blue"); detected from the photo, manual wins. Search "blue" matches the group; borderline shades go to whichever group they're closest to (tune later) |
| About | pattern | solid, floral, stripes, plaid, graphic, abstract, polka dot; not on jewellery |
| About | **materials** | like tags: one or more from the type's list, each with an optional percentage ("Cotton 55% · Polyester 45%"). Jewellery list: "looks like" tones (gold-tone, silver-tone, rose-gold-tone, bronze-tone), metals, stones & such (pearl, amber, enamel, glass…), other |
| About | **length** | only on types that have one (no N/A); options per type; shirts default to Hip and pants to Ankle unless set, so they never count as missing |
| About | **pockets** | good / meh / none / unrated; only on types that can have them |
| Origin | **where** | a shop (each shop marked secondhand or new once, so "secondhand" is derived; optional location, e.g. the Goodwill on Main St), or Gift / Handmade / Inherited / Swapped / Borrowed, or just Secondhand / New |
| Origin | **when** | exact date, a month, a year or a range ("Sep 2024", "2024", "2014–2018"); new items default to today |
| Origin | price | → cost per wear, shown de-emphasised next to it |
| In your wardrobe | **groups** | named, overlapping sets (Main, Formal, Cozy, Outdoor, Active…); new items in Main. Activewear is a group, not a type: a sports tee is a Shirt, leggings are Pants |
| In your wardrobe | tags | free, `key:value` allowed |
| In your wardrobe | **To do** | flag: something to do with it (mend, hem, alter…), details in notes |
| In your wardrobe | notes | one free field |
| More | sleeves, fit, heel | chips, only on the types they fit |
| More | details | embellishments, or an explicit None |
| More | **front** | closes / open (cardigans, jackets, coats); default closes; drives "buttoned" styling |
| More | **weather** | Cold / Hot, blank = any weather; coats and jackets autofill Cold, shorts Hot |
| More | size | free text |
| — | catch-all | imported fields not modelled yet (sub-type, neckline, necklace style, AI notes, product link): read-only, deletable |

- **Suggestion fields** (pattern, materials, details): while empty they offer the few values most used across the
  wardrobe, the special value (N/A, None) and "…" for the full list plus free-form entry; once one is picked
  the suggestions hide and only the picks show (multi-value fields keep a "+").
- Item detail: Other details and More are one section, **More**, folded by default (with imported extras).
- Times worn: from the wear log, plus manual increments.
- **Retire** with a reason (holes, don't like, doesn't fit…); retired items are kept forever.
- **Complete**: an item is incomplete until it has a colour (autofilled), a length (where the type has one and
  no default) and a photo with the background removed. Brand and material are optional (N/A still available).
  In lists: a tiny dot, the colour of amber the stone (#C8701B). In forms: the missing field itself is outlined
  in a quiet amber (underline on an empty input, borders on its chips; 40). `incomplete` search filter. **Fill
  in** mode (with Skip) steps through incomplete items showing only the missing fields, then carries on through
  items missing only brand or material (the header's FILL IN stays, muted, while just those are left).

### Photos (35)

- On-device pipeline, all reversible: remove background, erase, straighten (rotate-only), brighten/white
  balance; trimmed to the garment when the background goes. Each step is a switch; Revert to original; undo.
  Segmentation is MediaPipe's interactive segmenter on the CPU (the garment = what's at the photo's centre);
  ML Kit's subject segmentation crashed natively in Play services on the Pixel 6a.
- **Erase**: a tap takes out whatever is at that spot (e.g. a dress form), tap again to bring it back; Erase and
  Restore brushes for the rest (a brush keeps its size on screen); ✥ Move drags the zoomed photo around, and two
  fingers pinch and pan in any tool, never painting. ↺ UNDO steps back one tap or stroke; 1× resets the zoom. Erased pixels become transparent (no inpainting).

### Lists (both can be added to in the app)

- **Colour groups**: Black, Grey, White, Cream, Brown, Red, Orange, Yellow, Green, Blue (incl. navy and most
  teals), Purple, Pink, Gold, Silver, Multi (a colour-wheel swatch). Each colour also keeps its exact shade.
- **Materials, garments**: Cotton, Linen, Wool, Cashmere, Silk, Polyester, Rayon/viscose, Modal, Nylon,
  Elastane, Acrylic, Down; Denim, Jersey, Chiffon, Satin, Lace. ("Cotton blend" imports as Cotton.)
- **Materials, shoes and bags**: Leather, Faux leather, Suede, Canvas, Rubber, Mesh, Fabric, Synthetic.
- **Materials, jewellery**: looks like Gold-tone, Silver-tone, Rose-gold-tone, Bronze-tone; metals Gold,
  Gold-filled, Gold-plated, Silver, Sterling silver, Brass, Copper, Steel; stones & such Pearl, Amber, Glass,
  Crystal, Rhinestone, Enamel, Gemstone, Beads; other Wood, Resin, Plastic, Leather, Fabric.

## Types and slots

Slots hold **one** item or **stack**. A second item in a one-item slot is allowed (it's a log), it just shows
two. "Also wearing" holds only slotless items.

| Slot | Holds | Stack order (inner → outer) |
|---|---|---|
| Torso · base | one | |
| Torso · mid | stack | shirt → sweater → cardigan → jacket worn under a coat |
| Torso · outer | one | |
| Legs | stack | tights/leggings → skirt/pants/shorts (a dress ghosts here) |
| Feet | one | |
| Socks | one | |
| Necklace, Pin, Hands, Wrist, Head (hats and hair things) | stack | |
| Ears, Scarf, Belt, Bag | one | |

| Group | Type | Slots (first = default) | Length options | Also |
|---|---|---|---|---|
| Tops | Shirts | base, mid | Crop · Hip · Mid-thigh · Knee | sleeves |
| Tops | Cardigans | mid, outer | Crop · Hip · Mid-thigh · Knee · Midi · Ankle | front, pockets, sleeves |
| Tops | Sweaters | mid, base | Crop · Hip · Mid-thigh | sleeves |
| Outerwear | Jackets (incl. vests) | outer, mid | Crop · Hip · Mid-thigh · Knee · Midi · Ankle | front, pockets, weather Cold |
| Outerwear | Coats | outer | Hip · Mid-thigh · Knee · Midi · Ankle | front, pockets, weather Cold |
| Bottoms | Pants | legs | Cropped · Ankle · Full | fit, pockets |
| Bottoms | Skirts | legs | Mini · Knee · Midi · Maxi | pockets |
| Bottoms | Shorts | legs | — | pockets, weather Hot |
| — | Dresses | base + legs (ghost) | Mini · Knee · Midi · Maxi | pockets, sleeves |
| Shoes & socks | Shoes | feet | — | heel |
| Shoes & socks | Socks & tights | socks (socks), legs under (tights) | — | |
| Jewellery | Necklaces | necklace | — | |
| Jewellery | Rings | hands | — | size |
| Jewellery | Bracelets | wrist | — | |
| Jewellery | Other | pin (brooches), ears (earrings), else slotless | — | |
| Accessories | Scarves | scarf; torso mid/outer as a shawl | — | |
| Accessories | Hair | hair | — | |
| Accessories | Hats | head | — | |
| Accessories | Bags | bag | — | |
| Accessories | Belts | belt | — | |
| Accessories | Gloves | hands | — | weather Cold |

Every type gets "Details" (embellishments). Pockets types: the ones marked above. On adding, an item takes the
first of its slots that's open; dragging moves it to any slot.

## Outfits

- An outfit: items + optional photos (selfies). Mainly a **log**: wear entries are a date (+ optional label),
  any number per day.
- **Calendar** (21): month grid, a collage per day; days with several outfits show a tiny +. Tap any past
  day to log or backfill ("+ Log an outfit for <date>", or pick a recent outfit). Under the calendar: the day's
  collage; beside the date a + (another outfit that day) and × (remove from this day, confirmed); several → ‹ 1 / 2 ›.
  The calendar sizes to the screen (six-week months shrink the rows); today's number sits in a teal dot; a TODAY
  button appears when you're elsewhere. Controls are finger-sized.
- **Editor** (19–21): collage on top; one row per slot: Torso (base / mid / outer on a second line, centred),
  Legs, Feet, then a folded Accessories row (its thumbnails, or "none", on the right). A + only on completely
  empty rows; tap a row to pick for that slot; drag an item to move it; no hints on filled rows. Tapping an
  item opens the picker replacing it, with an "Add alongside" toggle. Floating "+ Add item": search + group
  chips (Main default); items with an open slot first, the rest under "Slot already filled", faded.
- **Styling** (10), set at the top of the sheet that opens when you tap the item, collage updates live; only
  items with something to style show it; nothing required: pants/skirt **tucked** (not / into top / into top
  + mid; drawn over them, belt on the waistband; also "worn over", e.g. swim shorts over a one-piece); layer
  **open / buttoned** (default open; needs front = closes); **scarf as a shawl**; **pin on** a chosen item
  (default outermost layer). Sleeves rolled: a label only.
- **Collage**, laid out automatically by slot, then adjustable. Rules: 10–12 and
  `docs/mockups/layout_prototype.py`. In short: photos cropped to the garment; sizes from garment length in
  units of a waist-length top; body on the left; layers step right and down (jackets + coats grouped, same-colour
  layers further apart); shoes mostly overlap the bottom of the legs, below them for shorts and skirts knee-length
  or shorter; socks peek under long hems; leggings only below a hem; accessories hug the outfit's outline on the
  right; bags overlap the collage, never above the shoulders; hats up-right of the outermost collar (sun hats
  above the head); then scaled to fill the frame. Hard rules: nothing transparent, no item more than 80% covered.
- Tapping a day's collage opens the editor; ⤢ FULL there saves and opens full screen. The picker has "+ NEW" to
  make an item (camera, gallery or name, then its review) that goes straight into the outfit.
- **Adjust** (44, 2A), on the editor's collage itself: tap a garment (thin dotted outline, its row lights up, a
  small toolbar under it: forward, back, Auto layout, let go), drag, pinch to resize/rotate; ↺ in the header
  undoes. **Full screen** (20): from the editor; swipe between days; items along the bottom; just for looking.

## Item list (28–33)

- Three-across photo grid; bottom bar Outfits / Items (search lives in the list, no tab).
- One search box that also takes filters, Raspberry-style: `black t-shirt`, `weather:cold`, `retired`,
  `todo`, `incomplete`, `brand:madewell`, `group:cozy`, `pockets:good`. Narrows in place; covers "do I already
  own…".
- Group as "MAIN ▾" in the header. Type chips: "All ▾" + Tops, Pants, Dresses, Skirts, Shoes; "All ▾" opens the type sheet:
  All, then section headings that are filters themselves (Tops, Outerwear, Bottoms, Dresses, Shoes &
  socks, Jewellery, Accessories) with their types under them, counts, packed into two columns (33).
- Going into an item and back keeps the search, group, type filter and scroll position.
- Say "pants", never "trousers".

## Item detail (35, 41–43)

- Header: photo (Adjust), name, type · brand, times worn and last worn. Tabs:
  - **Details**: About, Origin, In your wardrobe, Other details, Retire at the bottom; size, weather and front
    under More.
  - **Worn**: wears by month, worn with (computed from outfits), the item's outfits.
  - **Photos**.
- Text fields (name, brand, size, location, when, price, tags, notes) edit in their own row (44, 1A): an input in
  place with earlier values as chips (most used first, narrowing as you type), N/A or Today where they apply;
  return or a chip saves, and tapping away keeps what was typed.

## Adding an item (37–40)

- + on the item list: Take a photo / From gallery / Just a name.
- **Burst mode**: several photos in a row (or many from the gallery), reviewed one after another ("1 of 3",
  "Save & next photo").
- Review: the photo is processed while you look (background removed, straightened, colours found); type
  guessed; name suggested as a plain editable line. Up front: type, colour, brand, material, length where
  relevant, groups, then Origin (where, when = today, price). Under More: front, weather (autofilled), size,
  notes. From a name: brand and type parsed with a known-brands / type-words lookup; a silhouette until a photo.

## Insights

- Worn with (co-occurrence, ranked by lift so everyday shoes don't top everything; pairs seen together once are
  left out), cost per wear (muted, beside the price).
- Interchangeable ("like this"), picked by hand on the item's Details ("Like this", + add from items that can go
  in the same slot), e.g. "any of my 4 blue jeans". In the editor a row shows ⇄ n, and the picker that replaces
  it lists those first.
- Tapping a slot in the editor only ever offers items that can go in it, searching or not.
- Groups & shops (from the group menu on the item list): reorder, rename, add, delete groups; shops' secondhand /
  new and locations. Renames carry through to the items; deleting keeps the items.

## Visual style

- Stitch on pure white: **espresso #4A3426** for text and lines with warm fills (#F3EEEA, calendar days
  #F8F5F2, collage background #FDFBFA); **bright teal #1F8A8A** highlight (selected day, + marks, Add item; no
  glow); amber #C8701B for missing things (27, 40).
- An item with no photo yet shows its type's silhouette (shirt, coat, pants, belt…) filled with its main colour, in
  lists and in collages; a name like "Orange jacket" sets the colour group when it's added.
- Menus, dialogs and sheets are white (no Material lavender); the item page has ‹ and ADJUST / ADD PHOTO under
  its photo.
- Rounded soft fills, solid hairlines, no dotted lines except the Adjust selection. IBM Plex Mono for dates,
  labels and buttons; Work Sans for names and values. Narrow label column.
- Ruled out: Raspberry's palette, dark mode, calendar tinted by outfit colour, cubbies, the mannequin.

## OpenWardrobe import (one-off)

Exported 2026-11-30 to `~/Downloads/openwardrobe-export/` (`data.json`; `images/` named by blob path with
`/` → `__`). 277 items, 115 outfits, wear history from 2025-12.

| OpenWardrobe | Becomes |
|---|---|
| Category (+ Jewellery type for jewellery) | type: Tops → Shirts; Sweaters, Cardigans, Coats, Pants, Skirts, Shorts, Dresses, Hats, Bags, Belts, Scarves as is; Jackets + Vests → Jackets; Activewear + Swimwear → their real type (Shirts, Pants, Shorts…; the one-piece swimsuit and bikini top → Shirts, bikini bottoms → Shorts) in an "Active" group; Footwear → Shoes; Hosiery → Socks & tights; Necklaces / Rings / Bracelets; Brooches → Other; Hair Accessories → Hair; Other Accessories → Gloves |
| Title, size, pattern | same |
| Brand (incl. "N/A") | brand, N/A kept |
| Main / additional colour (group + shade + hex) | colours |
| Primary / secondary material; Metal, Stone | materials, no percentages |
| Source, Secondhand, tag `source:X` | where: the tagged shop (marked secondhand per the flag), else Gift / Handmade / Inherited / Swapped / Borrowed, else Secondhand / New |
| Purchase price, `costValue`, purchase date | price, when |
| Tags `high school`, `college` | when: 2014–2018, 2018–2022 |
| Tag `pockets`, embellishment "Pockets" | pockets: unrated |
| Tags `condition:*`, `needs hemming`, `pilling`; condition "Needs Repair" | To do, tag text as the note |
| Other tags | tags |
| Seasons | weather: Summer → Hot, Winter → Cold, else blank |
| Dress / coat / jacket / skirt length | length (the 10 garments without one get asked once; a skirt counts as midi until then) |
| Sleeve length, embellishments, fit, heel height | Sleeves, Details, Fit, Heel |
| Sub-type, neckline, necklace style, AI notes, product link | catch-all |
| Style, occasions, sleeve type, toe / heel / boot details, design details, other conditions, resale value, service history, planned dates | dropped |
| Wardrobes Main, Outdoor, Special purpose, Cozy jail, Fit issues jail, Purgatory | groups (sort Fit issues / Purgatory by hand later) |
| Wardrobe Archive | retired, reason blank |
| `itemWearDates` / `outfitWearDates` | wear log |
| Outfit collage positions (85) | manual layout |
| Outfit notes (skip "None"), outfit occasions | notes, tags |
| `imageHasBackground: true` (35) | background removal on first open |
| Outfits in group "Suggested" (15, never worn) | dropped |
