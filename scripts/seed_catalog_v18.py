# -*- coding: utf-8 -*-
"""v18: залив стартових позицій каталогу на сервер LionStore.
1) Оновлює характеристики розділів «Захисне скло» і «Телефони» (ТЗ 30.11).
2) Створює позиції захисного скла (моделі з «дружить з»).
3) Створює тимчасові позиції телефонів (33 шт) з памʼяттю і блоком.
Кирилиця йде через json ensure_ascii — кодування консолі не ламає дані.
"""
import json, re, urllib.request

KEY = "dc3527cd9fb934444c37fd508cef6b699a7a60a5ca3250cc"
BASE = "http://92.5.161.19:8080"

A_BRAND = "Бренд"
A_MODEL = "Модель"
A_GLASS = "Тип скла"
A_REGION = "Регіон"
A_STRENGTH = "Міцність"
A_COMPAT = "Дружить з"
A_LINE = "Лінійка"
A_MEM = "Памʼять"
A_BLOCK = "Блок"
A_STATE = "Стан"

SEC_GLASS = "Захисне скло"
SEC_PHONES = "Телефони"
CAT_NEW = "Смартфони нові"

GLASS_ATTRS = [A_BRAND, A_MODEL, A_GLASS, A_REGION, A_STRENGTH, A_COMPAT]
PHONE_ATTRS = [A_BRAND, A_LINE, A_MEM, A_BLOCK, A_REGION, A_STATE]

GLASS_LINES = """
iPhone 6/6S
iPhone 7/8/SE
iPhone 7 Plus/8 Plus
iPhone X/XS/11 Pro
iPhone XR/11
iPhone XS Max/11 Pro Max
iPhone 12 mini
iPhone 12/12 Pro
iPhone 12 Pro Max
iPhone 13 mini
iPhone 13/13 Pro/14
iPhone 13 Pro Max/14 Plus
iPhone 14 Pro
iPhone 14 Pro Max
iPhone 15/16
iPhone 15 Plus/16 Plus
iPhone 15 Pro
iPhone 15 Pro Max
iPhone 16 Pro/17
iPhone 16 Pro Max
iPhone 17 Pro/18 Pro
iPhone 17 Pro Max/18 Pro Max
Samsung Galaxy A02/A022, A02s/A025, M02s/M025, A03 Core/A032, A03/A035, A03s/A037, A12/A125, A13 4G/A135, A13 5G/A136, A23 4G/A235, A32 5G/A326, M02/M022, M12/M127, M23 5G/M236, M32 5G/M326, M33 5G/M336, Oppo A11, A5, Realme 5
Samsung Galaxy A05/A055, A06 4G/A065, A06 5G/A066, A07/A075, M05/M055, M06/M065, M07 4G/M075, F05/E055, F06 5G/E066, F07 4G/E075, F70e/E076, Xiaomi Redmi 13C
Samsung Galaxy A05s/A057, A06/A065, M14 4G/M145
Samsung Galaxy A10/A105, A10s/A107, M01s/M017, M10/M105
Samsung Galaxy A11/A115, M11/M115
Samsung Galaxy A12/A125, A12/A127F, A32 5G/A326, A04/A045, A04s/A047, A04 Core, Xiaomi Redmi 9
Samsung Galaxy A14 4G/A145, A14 5G/A146, M14 5G/M146
Samsung Galaxy A15 4G/A155F, A15 5G/A156, F15 5G, M15 5G
Samsung Galaxy A16 5G/A166, A17/A175, A17 5G/A176, A18/A185, A26 5G/A266, M16/M166, M17 5G/M176, M17e 5G/M076, M36/M366, F16/E166, F17/E176, F36/E366
Samsung Galaxy A20/A205, A30/A305, A30s/A307, A50/A505, A50s/A507, M30/M305, M30s/M307
Samsung Galaxy A20s/A207, Redmi 9
Samsung Galaxy A21/A215, A21s/A217
Samsung Galaxy A22 4G/A225, A31/A315, A32 4G/A325, A33 5G/A336, M32/M325, F22/E225F
Samsung Galaxy A22 5G/A226
Samsung Galaxy A24 4G/A245F, M34 5G/M346, A15 4G/A155F, A15 5G/A156, A25 5G/A256
Samsung Galaxy A27/A276, A36 5G/A366, A37/A376, A56/A566, A57/A576, M36/M366, M47/M476, F56/E566, M56/M566, S24 FE/S721, S25 FE/S731, S26 FE/S741
Samsung Galaxy A34 5G/A346
Samsung Galaxy A35/A356, A55/A556, M35/M356
Samsung Galaxy A51/A515, A51 5G/A516, A52 4G/A525, A52 5G/A526, A52s 5G/A528, A53 5G/A536, M31s/M317, S20FE, Xiaomi Redmi Note 10S
Samsung Galaxy A54 5G/A546, S23 FE/S711
Samsung Galaxy A60/A606, M40/M405
Samsung Galaxy A70/A705, A70s/A707, A42 5G/A426, M42 5G/M426
Samsung Galaxy A71/A715, A72/A725, A73 5G/A736, A81/AN815F, A91/A915, M52/M525, M53/M536, M62/M625, Note 10 Lite, Xiaomi Redmi K40, K40 Pro
Samsung Galaxy S20 Ultra/G988
Samsung Galaxy S20/G980
Samsung Galaxy S21 FE/G990
Samsung Galaxy S21 Plus/G996
Samsung Galaxy S21 Ultra/G998
Samsung Galaxy S21/G991
Samsung Galaxy S22 Plus/S906, S23 Plus/S916
Samsung Galaxy S22 Ultra/S908
Samsung Galaxy S22/S901, S23/S911
Samsung Galaxy S23 Ultra/S918
Samsung Galaxy S24 Plus/S926
Samsung Galaxy S24 Ultra/S928
Samsung Galaxy S24/S921, S25/S931
Samsung Galaxy S25 Edge/S937
Samsung Galaxy S25 Plus/S936
Samsung Galaxy S25 Ultra/S938
Samsung Galaxy S25 Ultra/S938
Samsung Galaxy S25/S931
Samsung Galaxy S26 Plus/S947
Samsung Galaxy S26 Ultra/S948
Samsung Galaxy S26 Ultra/S948
Samsung Galaxy S26/S942
Samsung Galaxy S26/S942
Xiaomi Poco M3 Pro, Poco M3 Pro 5G, Redmi Note 10 5G, Oppo Realme 6
Xiaomi Poco F5, Redmi Note 12 Turbo, Redmi Note 13 5G
Xiaomi Poco M6 Plus 5G
Xiaomi Poco X7
Xiaomi Poco C71
Xiaomi Redmi 7A
Xiaomi Redmi K20, Redmi K20 Pro, Mi 9T, Vivo V15 Pro
Xiaomi Redmi 9, Redmi 9 Prime, Samsung Galaxy A20s 4G/A207
Xiaomi Redmi 9A, 9 Activ, 9C, 9i, 10A, Vivo Y27
Xiaomi Redmi 9T
Xiaomi Redmi 10 5G, Redmi A1, Redmi A1 Plus, Redmi A2, Redmi A2 Plus, Redmi Note 11E, Redmi Note 11R 5G, Mi 10 Lite 5G, Poco M4 5G, Poco M5, Vivo Y01
Xiaomi Redmi 10C, Redmi 10 Power, Poco C40, Poco C55, Poco C61, Redmi 12C, Redmi 11A, Redmi A3, Redmi A3X
Xiaomi Redmi 12 4G, Redmi 12 5G, Redmi 13 4G, Redmi 13 5G, Redmi Note 12R, Redmi Note 13R, Redmi 13X, Poco M6 Pro
Xiaomi Redmi 13C 4G, Redmi 13C 5G, Redmi 13R, Poco C65, Poco M6 5G
Xiaomi Redmi 14C 4G, 5G, 14R, 17C, A3 Pro, A5 4G Global, A7 4G, Poco C71, C75, M7
Xiaomi Redmi 15 4G, 5G EU, Poco M7 4G EU (171*82)
Xiaomi Redmi 15 4G, 5G Global (169.5*80.5)
Xiaomi Redmi 15C 4G EU, Poco C81, C81 Pro, C85 4G, C85 5G (173*81)
Xiaomi Redmi 15C 4G, 5G Global, 15A 5G, 17 5G, A7 Pro 4G, A7 Pro 5G, R70, R70M (171.6*79.5)
Xiaomi Redmi Note 7, Redmi Note 7 Pro
Xiaomi Redmi Note 8
Xiaomi Redmi Note 8 Pro
Xiaomi Redmi Note 9, Redmi Note 9 5G, Redmi Note 9T, Redmi 10X 4G, Oppo F11 Pro
Xiaomi Redmi Note 9 Pro, Redmi Note 9S, Poco X3, Poco X3 NFC, Poco X3 Pro, Mi 10i, Mi 10T Lite, Mi 11T, Redmi K30
Xiaomi Redmi Note 10, Redmi Note 10S
Xiaomi Redmi Note 10 5G, Redmi 10, Redmi 10 Prime, Redmi Note 10T 5G, Redmi Note 11 4G (2021), Redmi Note 11SE
Xiaomi Redmi Note 10 Pro,10 Pro Max,11 Pro,11 Pro Plus,11E Pro,Redmi K40,K40S,K40 Pro,K50,Mi 11i,Mi 11X Pro,MI 13T,13T Pro/Poco M7 Pro 5G
Xiaomi Redmi Note 11 (2022), Redmi Note 11S (2022), Redmi Note 10, Redmi Note 10S, Redmi Note 12S, Poco M4 Pro (2022)
Xiaomi Redmi Note 11T Pro, Redmi Note 11T Pro Plus, Poco X4 GT, Redmi Note 12T Pro, Redmi K50i
Xiaomi Redmi Note 12 4G, Redmi Note 12 5G, Poco X5
Xiaomi Redmi Note 12 Pro
Xiaomi Redmi Note 12 Pro Plus 5G
Xiaomi Redmi Note 13 Pro 4G
Xiaomi Redmi Note 13 Pro 5G, Redmi Turbo 3, Redmi Turbo 4, Poco X6 5G, Poco X6 Pro 5G, Poco F6 5G
Xiaomi Redmi Note 13 Pro Plus, Note 14 Pro 4G, 5G, Note 14 Pro Plus 5G
Xiaomi Redmi Note 15 5G Global, Poco M8 (164*75.4*7.4)
Xiaomi Redmi Note 15 Pro 4G Global (163.2*76.3*8)
Xiaomi Redmi Note 15 Pro Plus Global (163.3*78.3*7.9)
"""

PHONE_LINES = """
Samsung A07 4/128 No Adapter
Samsung A17 8/256 No Adapter
Samsung A36 6/128 No Adapter
Samsung A27 8/256 No Adapter
Samsung A37 8/256 No Adapter
Xiaomi Redmi A5 3/64 No Adapter
Xiaomi Redmi A5 4/128 No Adapter
Xiaomi Redmi A5 4/128 15W
Xiaomi Redmi A7 Pro 4/128 No Adapter
Xiaomi Redmi A7 Pro 4/128 15W
Xiaomi Redmi 15C 4/128 No Adapter
Xiaomi Redmi 15C 8/256 No Adapter
Xiaomi Redmi Note 14 8/128 33W
Xiaomi Redmi Note 14 8/256 33W
Xiaomi Redmi 15 8/256 No Adapter
Xiaomi Redmi Note 15 6/128 No Adapter
Xiaomi Redmi Note 15 6/128 33W
Xiaomi Redmi Note 15 8/256 No Adapter
Xiaomi Redmi Note 15 8/256 33W
Xiaomi Redmi Note 14 8/256 No Adapter
Xiaomi Redmi Note 15 Pro 8/256 No Adapter
Xiaomi Redmi Note 15 Pro 8/256 45W
Xiaomi Redmi Note 15 Pro 5G 8/256 45W
Xiaomi Redmi Note 15 Pro 5G 8/512 No Adapter
Xiaomi Redmi Note 15 Pro 5G 12/512 45W
Xiaomi Poco C85 8/256 33W
Xiaomi Poco M8 5G 8/256 45W
Xiaomi Poco X7 Pro 5G 8/256 90W
Realme 14X 5G (C75) 8/256 No Adapter
Motorola G06 4/64 No Adapter
Motorola G06 4/256 No Adapter
Motorola G06 Power 4/256 No Adapter
Motorola Edge 60 Fusion 5G 8/256 No Adapter
"""


def req(path, data=None):
    body = json.dumps(data, ensure_ascii=True).encode("utf-8") if data is not None else None
    r = urllib.request.Request(
        BASE + path,
        headers={"X-API-Key": KEY, "Content-Type": "application/json"},
        data=body,
    )
    return json.load(urllib.request.urlopen(r, timeout=120))


def brand_of(seg, inherited):
    s = seg.strip().lower()
    if s.startswith("samsung") or " galaxy" in " " + s:
        return "Samsung"
    if s.startswith("iphone"):
        return "Apple"
    if s.startswith("xiaomi") or s.startswith("redmi") or s.startswith("poco") or s.startswith("mi "):
        return "Xiaomi"
    if s.startswith("oppo"):
        return "Oppo"
    if s.startswith("realme"):
        return "Realme"
    if s.startswith("vivo"):
        return "Vivo"
    return inherited


BRAND_PREFIXES = ("samsung", "xiaomi", "oppo", "realme", "vivo", "poco")


def norm_name(seg, brand):
    t = seg.strip()
    low = t.lower()
    for b in BRAND_PREFIXES:
        if low.startswith(b):
            return b.capitalize() + t[len(b):]
    if low.startswith("iphone") or low.startswith("mi "):
        return t
    return brand + " " + t


def junk_segment(seg):
    # «5G EU», «(171*82)» тощо — фрагменти без назви моделі: пропускаємо
    s = re.sub(r"\bEU\b|Global|4G|5G", "", seg)
    s = re.sub(r"[\d.\-*xX()\s]", "", s)
    return len(s) == 0


def main():
    cat = req("/catalog")
    sections, categories, items = cat["sections"], cat["categories"], cat["items"]
    glass = next(s for s in sections if s["name"] == SEC_GLASS)
    phones = next(s for s in sections if s["name"] == SEC_PHONES)
    cat_new = next(c for c in categories if c["sectionId"] == phones["id"] and c["name"] == CAT_NEW)
    next_id = max([it.get("id", 0) for it in items] + [0]) + 1

    ops = []
    # 1) характеристики розділів
    for sec, attrs in ((glass, GLASS_ATTRS), (phones, PHONE_ATTRS)):
        ops.append({
            "op": "upsert", "col": "cat_sections", "match": "id",
            "items": [{"id": sec["id"], "name": sec["name"], "attrs": attrs, "icon": sec.get("icon", "")}],
        })

    existing_names = {it["name"].strip().lower() for it in items}

    # 2) захисне скло
    glass_docs = []
    skipped = 0
    for line in GLASS_LINES.strip().splitlines():
        line = line.strip()
        if not line:
            continue
        has_eu = re.search(r"\bEU\b", line) is not None
        has_gl = "Global" in line
        region = "EU" if has_eu and not has_gl else ("Global" if has_gl and not has_eu else "")
        parsed = []
        inh = "Samsung"
        for seg in [s.strip() for s in line.split(",") if s.strip()]:
            b = brand_of(seg, inh)
            inh = b
            parsed.append((norm_name(seg, b), b, seg))
        parsed = [(nm, b, seg) for (nm, b, seg) in parsed if not junk_segment(seg) and len(nm) > 2]
        for idx, (nm, b, seg) in enumerate(parsed):
            key = nm.strip().lower()
            if key in existing_names:
                skipped += 1
                continue
            existing_names.add(key)
            attrs = {A_BRAND: b, A_MODEL: nm}
            if region:
                attrs[A_REGION] = region
            others = [p[0] for j, p in enumerate(parsed) if j != idx]
            if others:
                attrs[A_COMPAT] = "; ".join(others)
            glass_docs.append({
                "id": next_id, "sectionId": glass["id"], "categoryId": None,
                "name": nm, "brand": b, "price": 0, "qty": 0, "isService": False,
                "warrantyKind": "", "warrantyMonths": 0, "attrs": attrs, "note": "",
            })
            next_id += 1

    # 3) телефони
    phone_docs = []
    for line in PHONE_LINES.strip().splitlines():
        line = line.strip()
        if not line:
            continue
        brand, rest = line.split(None, 1)
        m = re.search(r"(\d+\s*/\s*\d+)", rest)
        mem = m.group(1).replace(" ", "") if m else ""
        pre = rest[: m.start()].strip() if m else rest.strip()
        mb = re.search(r"(No Adapter|\d+W\b)", rest)
        block = mb.group(1) if mb else ""
        attrs = {A_BRAND: brand, A_LINE: pre}
        if mem:
            attrs[A_MEM] = mem
        if block:
            attrs[A_BLOCK] = block
        phone_docs.append({
            "id": next_id, "sectionId": phones["id"], "categoryId": cat_new["id"],
            "name": line, "brand": brand, "price": 0, "qty": 0, "isService": False,
            "warrantyKind": "", "warrantyMonths": 0, "attrs": attrs, "note": "",
        })
        next_id += 1

    if glass_docs:
        ops.append({"op": "upsert", "col": "cat_items", "match": "id", "items": glass_docs})
    if phone_docs:
        ops.append({"op": "upsert", "col": "cat_items", "match": "id", "items": phone_docs})

    res = req("/store/apply", {"ops": ops})
    print("apply:", json.dumps(res, ensure_ascii=True))

    after = req("/catalog")
    total = len(after["items"])
    brands = {}
    for it in after["items"]:
        b = (it.get("attrs") or {}).get(A_BRAND, "?")
        brands[b] = brands.get(b, 0) + 1
    glass_count = sum(1 for it in after["items"] if it["sectionId"] == glass["id"])
    phone_count = sum(1 for it in after["items"] if it["sectionId"] == phones["id"])
    print("total items:", total, "| glass:", glass_count, "| phones:", phone_count)
    print("by brand:", json.dumps(brands, ensure_ascii=True, sort_keys=True))
    print("skipped duplicates:", skipped)
    sec_after = {s["name"]: s["attrs"] for s in after["sections"]}
    print("glass attrs:", json.dumps(sec_after.get(SEC_GLASS), ensure_ascii=True))
    print("phones attrs:", json.dumps(sec_after.get(SEC_PHONES), ensure_ascii=True))


if __name__ == "__main__":
    main()
