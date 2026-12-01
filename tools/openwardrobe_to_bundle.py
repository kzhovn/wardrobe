#!/usr/bin/env python3
"""One-off: turn the OpenWardrobe export (data.json + images/) into a Wardrobe bundle zip.

Follows the import table in docs/requirements.md; the bundle format is docs/bundle.md.
Usage: tools/openwardrobe_to_bundle.py [export dir] [out.wardrobe.zip]
"""
import colorsys
import json
import os
import re
import sys
import zipfile
from collections import Counter

EXPORT = os.path.expanduser(sys.argv[1] if len(sys.argv) > 1 else '~/Downloads/openwardrobe-export')
OUT = sys.argv[2] if len(sys.argv) > 2 else 'openwardrobe.wardrobe.zip'
ARCHIVE = 'Archive'
TODO_TAGS = ('needs hemming', 'pilling')
WHEN_TAGS = {'high school': ('2014', '2018'), 'college': ('2018', '2022')}
NOT_SHOPS = ('Gift', 'Inherited', 'Handmade', 'Swapped', 'Borrowed')
SHOP_NAMES = {'thredup': 'ThredUp', 'etsy': 'Etsy'}

CATEGORY = {'Tops': 'shirts', 'Sweaters': 'sweaters', 'Cardigans': 'cardigans', 'Jackets': 'jackets', 'Vests': 'jackets',
            'Coats': 'coats', 'Pants': 'pants', 'Skirts': 'skirts', 'Shorts': 'shorts', 'Dresses': 'dresses',
            'Footwear': 'shoes', 'Hosiery': 'socks_tights', 'Scarves': 'scarves', 'Hair Accessories': 'hair',
            'Hats': 'hats', 'Bags': 'bags', 'Belts': 'belts', 'Other Accessories': 'gloves'}
JEWELLERY = {'Necklaces': 'necklaces', 'Rings': 'rings', 'Bracelets': 'bracelets'}
MATERIALS = {'Rayon / Viscose': 'Rayon/viscose', 'Cotton Blend': 'Cotton', '100% Cotton': 'Cotton',
             'Elastane / Spandex': 'Elastane', 'Polyamide / Nylon': 'Nylon', 'Leather (Genuine)': 'Leather',
             'Wool Blend': 'Wool', '100% Wool': 'Wool', '100% Linen': 'Linen', 'Linen Blend': 'Linen',
             'Silk Blend': 'Silk', '100% Silk': 'Silk', '100% Cashmere': 'Cashmere', 'Jersey Knit': 'Jersey',
             'Faux Leather': 'Faux leather', 'Faux Fur': 'Faux fur'}
METALS = {'Gold': 'Gold-tone', 'Silver': 'Silver-tone'}
SLEEVES = {'Short Sleeve': 'Short', 'Long Sleeve': 'Long', '3/4 Sleeve': '3/4', '3-4th Sleeve': '3/4', 'Sleeveless': 'Sleeveless'}
DRESS_LENGTH = {'Thigh Length': 'Mini', 'Knee Length': 'Knee', 'Calf Length': 'Midi', 'Ankle Length': 'Maxi'}
SKIRT_LENGTH = {'Mini': 'Mini', 'Knee Length': 'Knee', 'Calf Length': 'Midi', 'Midi': 'Midi', 'Maxi': 'Maxi',
                'Full Length': 'Maxi', 'Ankle Length': 'Maxi'}
OUTER_LENGTH = {'Short': 'Hip', 'Mid Length': 'Knee', 'Long': 'Ankle'}
POCKET_TYPES = {'cardigans', 'jackets', 'coats', 'pants', 'skirts', 'shorts', 'dresses'}
AUTO_WEATHER = {'jackets': 'cold', 'coats': 'cold', 'gloves': 'cold', 'shorts': 'hot'}
# Inner first inside torso mid (a jacket there is worn under a coat).
MID_ORDER = {'shirts': 0, 'sweaters': 1, 'cardigans': 2, 'scarves': 3, 'jackets': 4}


def attrs(det):
    """Field id → list of values (names for choices, hexes kept separately)."""
    out = {}
    for sec in det['attributes']['sections']:
        for e in sec['elements']:
            v = [x for x in (e.get('values') or []) + [s['name'] for s in e.get('selected') or []] if x]
            if v:
                out[e['id']] = v
    return out


OW_GROUP = {'Navies and Blues': 'Blue', 'Greens': 'Green', 'Pinks': 'Pink', 'Yellows': 'Yellow', 'Purples': 'Purple',
            'Browns & Tans': 'Brown'}
BY_NAME = [(r'pink|rose(?! beige)|blush|fuchsia|magenta', 'Pink'), (r'aubergine|plum|purple|lilac|lavender|violet|periwinkle', 'Purple'),
           (r'mint|sage', 'Green'), (r'orange|tangerine|coral|terracotta|rust|salmon|bittersweet|peach', 'Orange')]


def colour_group(hexcode, ow_group, shade):
    """OpenWardrobe's own group and shade name first; the hue only where those leave it open."""
    for pattern, group in BY_NAME:
        if re.search(pattern, shade, re.I):
            return group
    if ow_group == 'Metallics':
        return 'Silver' if re.search(r'silver|pewter|platinum|chrome|steel|grey|gray', shade, re.I) else 'Gold'
    if ow_group == 'Whites & Creams':
        return 'White' if re.search(r'white|icy', shade, re.I) else 'Cream'
    if ow_group == 'Blacks & Greys':
        return 'Black' if re.search(r'black|charcoal|onyx|jet', shade, re.I) else 'Grey'
    if ow_group == 'Reds & Oranges':
        return 'Red'
    if ow_group in OW_GROUP:
        return OW_GROUP[ow_group]
    return hue_group(hexcode)


def hue_group(hexcode):
    """Colour group from the hex alone (Aquas, and later colours found in photos)."""
    r, g, b = (int(hexcode[i:i + 2], 16) / 255 for i in (0, 2, 4))
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    h *= 360
    if v < 0.2:
        return 'Black'
    if s < 0.15:
        if v > 0.92:
            return 'White'
        return 'Cream' if v > 0.75 and r > b + 0.03 else ('Black' if v < 0.3 else 'Grey')
    if 20 <= h < 50 and s < 0.35 and v > 0.75:
        return 'Cream'
    if 10 <= h < 50 and v < 0.6:
        return 'Brown'
    if h < 12 or h >= 345:
        return 'Red'
    if h < 40:
        return 'Orange'
    if h < 65:
        return 'Yellow' if v > 0.55 else 'Green'
    if h < 180:
        return 'Green'
    if h < 255:
        return 'Blue'
    if h < 290:
        return 'Purple'
    return 'Pink'


def colours(det):
    out = []
    for sec in det['attributes']['sections']:
        for e in sec['elements']:
            if e['id'] not in ('Main Color', 'Additional Colors'):
                continue
            for ow_group, shades in (e.get('colorSelections') or {}).items():
                for c in shades:
                    out.append({'group': colour_group(c['hex'], ow_group, c['name']), 'shade': c['name'], 'hex': c['hex'].lower()})
    return out


def item_type(det, title):
    cat = det['itemCategory']
    if cat == 'Jewellery':
        return JEWELLERY.get((attrs(det).get('Jewellery Type') or [''])[0], 'jewellery_other')
    if cat in ('Activewear', 'Swimwear'):
        t = title.lower()
        return 'shorts' if re.search(r'short|bottom', t) else 'pants' if re.search(r'legging|pants', t) else 'shirts'
    return CATEGORY[cat]


def length(a, typ, title):
    if typ == 'dresses':
        return DRESS_LENGTH.get((a.get('Dress Length') or [''])[0])
    if typ == 'skirts':
        return SKIRT_LENGTH.get((a.get('Length') or [''])[0])
    if typ == 'pants':
        if re.search(r'crop|capri', title, re.I):
            return 'Cropped'
        return 'Full' if 'Full Length' in a.get('Length', []) else None
    if typ in ('coats', 'jackets'):
        return OUTER_LENGTH.get((a.get('Coat Length') or a.get('Jacket Length') or [''])[0])
    return None


def photo_file(url):
    return os.path.join(EXPORT, 'images', url.split('?')[0].split('owprodimage.blob.core.windows.net/')[1].replace('/', '__'))


def main():
    d = json.load(open(os.path.join(EXPORT, 'data.json')))
    wardrobes = {w['id']: 'Main' if w['name'].strip() == 'Main Wardrobe' else w['name'].strip() for w in d['wardrobes']}
    items_src, det_src = d['items'], d['itemDetails']

    shops, items, photos = {}, [], {}
    for iid, it in items_src.items():
        det = det_src[iid]
        a = attrs(det)
        title = it['title']
        typ = item_type(det, title)
        tags = a.get('Personal Tags', [])
        source = (a.get('Source') or [None])[0]
        secondhand = (a.get('Secondhand/Thrifted/Vintage') or [None])[0]
        src_tags = [t.split(':', 1)[1] for t in tags if t.startswith('source:')]

        where, detail = None, None
        if source in NOT_SHOPS:
            where, detail = source, (src_tags[0] if src_tags else None)
        elif src_tags:
            where = SHOP_NAMES.get(src_tags[0], src_tags[0].title())
            shops[where] = shops.get(where, False) or secondhand == 'Yes'
        elif source == 'Purchased' and secondhand:
            where = 'Secondhand' if secondhand == 'Yes' else 'New'

        when_from = when_to = None
        for t, (f, to) in WHEN_TAGS.items():
            if t in tags:
                when_from, when_to = f, to
        # The "high school" / "college" tags were set on purpose, so they win over a purchase date.
        if not when_from and a.get('Purchase Date'):
            when_from = a['Purchase Date'][0]

        todo_notes = [t.split(':', 1)[1] if t.startswith('condition:') else t
                      for t in tags if t.startswith('condition:') or t in TODO_TAGS]
        if 'Needs Repair' in a.get('Condition', []):
            todo_notes.append('needs repair')
        keep_tags = [t for t in tags if not t.startswith(('source:', 'condition:'))
                     and t not in TODO_TAGS and t not in WHEN_TAGS and t != 'pockets']

        embellish = a.get('Embellishments', [])
        has_pockets = 'pockets' in tags or 'Pockets' in embellish
        details = {}
        if a.get('Sleeve Length'):
            details['sleeves'] = [SLEEVES.get(a['Sleeve Length'][0], a['Sleeve Length'][0])]
        if [e for e in embellish if e != 'Pockets']:
            details['details'] = [e for e in embellish if e != 'Pockets']
        if a.get('Fit'):
            details['fit'] = a['Fit']
        if a.get('Heel Height'):
            details['heel'] = a['Heel Height']

        extra = {}
        # The item's own sub-type ("Footwear Type": Casual Shoes), not toe / heel / jewellery types.
        for k in a:
            if k.endswith(' Type') and k not in ('Jewellery Type', 'Toe Type', 'Heel Type'):
                extra['Kind'] = ', '.join(a[k])
        for k, label in (('Neckline', 'Neckline'), ('Necklace Style', 'Necklace')):
            if a.get(k):
                extra[label] = ', '.join(a[k])
        if a.get('Notes'):
            extra['Imported'] = a['Notes'][0]
        link = next((x['value'] for x in det.get('actions') or [] if x['id'] == 'productLink'), None)
        if link:
            extra['Link'] = link

        seasons = set(a.get('Seasons', []))
        weather = 'hot' if seasons == {'Summer'} else 'cold' if seasons == {'Winter'} else AUTO_WEATHER.get(typ)

        materials = [{'name': MATERIALS.get(m, m)} for m in a.get('Primary Material', []) + a.get('Secondary Materials', [])]
        materials += [{'name': METALS.get(m, m)} for m in a.get('Metal', [])] + [{'name': s} for s in a.get('Stone', [])]
        seen = set()
        materials = [m for m in materials if not (m['name'] in seen or seen.add(m['name']))]

        groups = [wardrobes[w] for w in it.get('wardrobeIds', []) if wardrobes[w] != ARCHIVE]
        if det['itemCategory'] in ('Activewear', 'Swimwear'):
            groups.append('Active')
        retired = any(wardrobes[w] == ARCHIVE for w in it.get('wardrobeIds', []))

        urls = [det['imageUrl']] + (det.get('additionalImageUrls') or [])
        item_photos = []
        for n, url in enumerate(urls):
            name = f'{iid}-{n}'
            photos[name] = photo_file(url)
            item_photos.append({'file': name, 'removeBackground': n == 0 and bool(det.get('imageHasBackground'))})

        price = float(a['Purchase Price'][0]) if a.get('Purchase Price') else det.get('costValue')
        brand = (a.get('Brand') or [None])[0]
        items.append({k: v for k, v in {
            'id': iid, 'name': title, 'type': typ, 'brand': brand,
            'colours': colours(det), 'pattern': (a.get('Pattern') or [None])[0], 'materials': materials,
            'length': length(a, typ, title), 'pockets': 'has' if has_pockets and typ in POCKET_TYPES else None,
            'where': where, 'whereDetail': detail, 'whenFrom': when_from, 'whenTo': when_to, 'price': price,
            'groups': groups, 'tags': keep_tags, 'todo': bool(todo_notes), 'notes': '; '.join(todo_notes),
            'details': details, 'weather': weather, 'size': (a.get('Size') or [None])[0], 'extra': extra,
            'photos': item_photos,
            # Archive's own date is unknown; December 2025 is when the archive was set up.
            'retiredOn': '2025-12' if retired else None, 'retireReason': '' if retired else None,
        }.items() if v not in (None, [], {}, '')} | {'todo': bool(todo_notes)})

    by_id = {i['id']: i for i in items}
    outfits, wears = [], []
    skipped = 0
    for oid, o in d['outfitDetails'].items():
        if o['outfitGroup'] != 'Saved':
            continue
        if o.get('collage'):
            entries = [(c['itemId'], {'x': c['relativeCenterX'], 'y': c['relativeCenterY'], 'scale': c['scale'],
                                      'rotate': c['rotate'], 'z': c['zIndex']}) for c in o['collage']['images']]
        else:
            entries = [(i, None) for i in (o.get('itemIds') or []) if i]
        entries = [(i, p) for i, p in entries if i in by_id]
        if not entries:
            skipped += 1
            continue
        outfits.append({'id': oid, 'items': place(entries, by_id)} | outfit_extras(o))
        for w in o.get('outfitWearDates') or []:
            wears.append({'outfitId': oid, 'date': w['date'][:10]})

    worn = Counter()
    outfit_items = {o['id']: {x['itemId'] for x in o['items']} for o in outfits}
    for w in wears:
        worn.update(outfit_items[w['outfitId']])
    for iid, it in by_id.items():
        extra_wears = (det_src[iid].get('timesWorn') or 0) - worn[iid]
        if extra_wears > 0:
            it['extraWears'] = extra_wears

    group_names = list(dict.fromkeys(wardrobes[w['id']] for w in d['wardrobes'] if wardrobes[w['id']] != ARCHIVE)) + ['Active']
    bundle = {'version': 1, 'items': items, 'outfits': outfits, 'wears': wears,
              'shops': [{'name': n, 'secondhand': s} for n, s in sorted(shops.items())],
              'groups': [{'name': n, 'position': i} for i, n in enumerate(group_names)]}

    with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr('bundle.json', json.dumps(bundle, ensure_ascii=False, indent=1))
        for name, path in photos.items():
            z.write(path, f'photos/{name}')

    # Self-check against the export.
    assert len(items) == len(items_src), (len(items), len(items_src))
    assert len(outfits) + skipped == sum(1 for o in d['outfitDetails'].values() if o['outfitGroup'] == 'Saved')
    assert all(os.path.exists(p) for p in photos.values())
    total_ow = sum(v.get('timesWorn') or 0 for v in det_src.values())
    total_new = sum(worn[i] + it.get('extraWears', 0) for i, it in by_id.items())
    assert total_new >= total_ow, (total_new, total_ow)
    print(f'{OUT}: {len(items)} items ({sum(1 for i in items if i.get("retiredOn"))} retired), {len(outfits)} outfits '
          f'({skipped} without items skipped), {len(wears)} wears, {len(photos)} photos, {len(shops)} shops')
    print('types:', dict(Counter(i['type'] for i in items).most_common()))
    print('colour groups:', dict(Counter(c['group'] for i in items for c in i.get('colours', [])).most_common()))
    print('incomplete length:', sum(1 for i in items if i['type'] in ('dresses', 'skirts', 'pants', 'coats', 'jackets', 'cardigans') and not i.get('length')))


def place(entries, by_id):
    """Slots per the type table; a second shirt goes over the first, a jacket under a coat."""
    types = [by_id[i]['type'] for i, _ in entries]
    out, base_taken = [], False
    for (iid, pos), typ in zip(entries, types):
        title = by_id[iid]['name'].lower()
        if typ == 'shirts':
            slot = 'TORSO_MID' if base_taken else 'TORSO_BASE'
            base_taken = True
        elif typ == 'dresses':
            slot, base_taken = 'TORSO_BASE', True
        elif typ in ('sweaters', 'cardigans'):
            slot = 'TORSO_MID'
        elif typ == 'jackets':
            slot = 'TORSO_MID' if 'coats' in types else 'TORSO_OUTER'
        elif typ == 'socks_tights':
            slot = 'LEGS' if 'tights' in title else 'SOCKS'
        elif typ == 'jewellery_other':
            slot = 'EARS' if 'earring' in title else 'PIN'
        else:
            slot = {'coats': 'TORSO_OUTER', 'pants': 'LEGS', 'skirts': 'LEGS', 'shorts': 'LEGS', 'shoes': 'FEET',
                    'necklaces': 'NECKLACE', 'rings': 'HANDS', 'gloves': 'HANDS', 'bracelets': 'WRIST',
                    'scarves': 'SCARF', 'hair': 'HEAD', 'hats': 'HEAD', 'bags': 'BAG', 'belts': 'BELT'}[typ]
        order = MID_ORDER.get(typ, 0) if slot == 'TORSO_MID' else (0 if typ == 'socks_tights' else 1) if slot == 'LEGS' else 0
        out.append({k: v for k, v in {'itemId': iid, 'slot': slot, 'order': order, 'placement': pos}.items() if v is not None})
    return out


def outfit_extras(o):
    a = {}
    for sec in o['attributes']['sections']:
        for e in sec['elements']:
            v = [x for x in (e.get('values') or []) + [s['name'] for s in e.get('selected') or []] if x and x != 'None']
            if v:
                a[e['id']] = v
    out = {}
    if a.get('notes'):
        out['notes'] = a['notes'][0]
    if a.get('occasions'):
        out['tags'] = a['occasions']
    return out


if __name__ == '__main__':
    main()
