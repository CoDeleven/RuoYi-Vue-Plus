"""Builds the destination data migration from the live public tree + dr5hn dataset + Wikidata labels.
Writes: out/02_destination_data.sql, out/02_destination_data_rollback.sql, out/decisions.json, out/*.csv
"""
import json, re, sys, unicodedata as ud, collections, csv, os
sys.path.insert(0, '.')
from langs import NONLATIN, LATIN
import places_curated as PC

os.makedirs('out', exist_ok=True)
rows = json.load(open('live/flat.json'))
byid = {r['id']: r for r in rows}
states = {s['id']: s for s in json.load(open('dl/states.json'))}
countries_ds = {c['id']: c for c in json.load(open('dl/countries.json'))}
l3m = {int(k): v for k, v in json.load(open('l3match.json')).items()}
# Rows with the same name in one country are different dataset entries (city vs region, county vs
# municipality...); pair_match.json gives each its own entry (in dataset order, by row id)
l3m.update({int(k): v for k, v in json.load(open('pair_match.json')).items()})
cm = {int(k): v for k, v in json.load(open('cmatch.json')).items()}
wd = json.load(open('wd_labels.json'))

CONT = {'Asia': 3, 'South America': 2, 'Central America': 5567, 'Africa': 1, 'Europe': 4,
        'North Africa & Middle East': 5566, 'North America': 5565, 'Australia & Oceania': 5}
L3 = [r for r in rows if r['level'] == 3]
CTRY = {r['id']: r for r in rows if r['level'] == 2}

def iso(cid):
    if cid == 174: return 'PS'
    c = countries_ds.get(cm.get(cid))
    return c['iso2'] if c else None

# ---------------------------------------------------------------- text helpers
SPECIAL = {'Đ': 'D', 'đ': 'd', 'Ł': 'L', 'ł': 'l', 'ı': 'i', 'İ': 'I', 'Ø': 'O', 'ø': 'o', 'Æ': 'AE', 'æ': 'ae',
           'Œ': 'OE', 'œ': 'oe', 'ß': 'ss', 'Þ': 'Th', 'þ': 'th', 'Ð': 'D', 'ð': 'd', 'Ħ': 'H', 'ħ': 'h',
           '–': '-', '—': '-', '‘': "'", '’': "'", 'ʻ': "'", 'ʼ': "'", '`': "'", '´': "'", 'ə': 'a', 'Ə': 'A'}
def ascii_fold(s):
    s = ''.join(SPECIAL.get(ch, ch) for ch in s)
    s = ud.normalize('NFKD', s)
    s = ''.join(ch for ch in s if not ud.combining(ch))
    s = re.sub(r'\s+', ' ', s).strip()
    out = s.encode('ascii', 'ignore').decode()
    return out
def nfc(s): return ud.normalize('NFC', re.sub(r'\s+', ' ', s).strip())
def norm(s): return re.sub(r'[^a-z0-9]', '', ascii_fold(s).lower())

SCRIPT = {  # unicode ranges that a native name in that language must contain
    'zh-hans': r'[一-鿿]', 'zh-hant': r'[一-鿿]', 'ja': r'[぀-ヿ一-鿿]',
    'ko': r'[가-힯]', 'th': r'[฀-๿]', 'lo': r'[຀-໿]', 'km': r'[ក-៿]',
    'my': r'[က-႟]', 'ru': r'[Ѐ-ӿ]', 'uk': r'[Ѐ-ӿ]', 'be': r'[Ѐ-ӿ]',
    'bg': r'[Ѐ-ӿ]', 'mk': r'[Ѐ-ӿ]', 'sr': r'[Ѐ-ӿ]', 'mn': r'[Ѐ-ӿ]',
    'kk': r'[Ѐ-ӿ]', 'ky': r'[Ѐ-ӿ]', 'tg': r'[Ѐ-ӿ]', 'ka': r'[Ⴀ-ჿ]',
    'hy': r'[԰-֏]', 'el': r'[Ͱ-Ͽ]', 'he': r'[֐-׿]', 'ar': r'[؀-ۿ]',
    'fa': r'[؀-ۿ]', 'ur': r'[؀-ۿ]', 'hi': r'[ऀ-ॿ]', 'ne': r'[ऀ-ॿ]',
    'bn': r'[ঀ-৿]', 'si': r'[඀-෿]', 'dz': r'[ༀ-࿿]', 'dv': r'[ހ-޿]',
    'am': r'[ሀ-፿]', 'ti': r'[ሀ-፿]'}

DATASET_FIRST = {'ja', 'el', 'th', 'si', 'zh-hans', 'zh-hant', 'hi'}
def short_native(s, lang):
    s = nfc(s)
    if lang in ('zh-hans', 'zh-hant'):
        for suf in ['壮族自治区', '回族自治区', '维吾尔自治区', '維吾爾自治區', '特别行政区', '特別行政區', '自治区', '自治區', '省', '市', '縣', '县']:
            if s.endswith(suf) and len(s) > len(suf) + 1: s = s[:-len(suf)]; break
    elif lang == 'ja':
        for suf in ['都', '府', '県']:
            if s.endswith(suf) and len(s) > 2 and s not in ('京都', '北海道'): s = s[:-1]; break
    elif lang == 'th':
        s = re.sub(r'^จังหวัด', '', s)
    elif lang == 'ko':
        s = re.sub(r'(특별자치도|특별자치시|특별시|광역시)$', '', s)
        if s.endswith('도') and len(s) >= 3 and not s.endswith(('남도', '북도')): s = s[:-1]
    elif lang in ('mk', 'sr'):
        s = re.sub(r'^(Општина|Град)\s+', '', s)
    elif lang == 'lo':
        s = re.sub(r'^(ແຂວງ|ນະຄອນຫຼວງ)\s*', '', s)
    elif lang == 'km':
        s = re.sub(r'^(ខេត្ត|រាជធានី)\s*', '', s)
    elif lang == 'bg':
        s = re.sub(r'^(Област|Община)\s+', '', s)
    elif lang == 'si':
        s = re.sub(r'\s+(පළාත|දිස්ත්‍රික්කය)$', '', s)
    elif lang == 'ar':
        s = re.sub(r'^(محافظة|ولاية|منطقة|إمارة|جهة|شعبية|بلدية)\s+', '', s)
    elif lang == 'fa':
        s = re.sub(r'^(استان|ولایت)\s+', '', s)
    elif lang == 'he':
        s = re.sub(r'^מחוז\s+', '', s)
    elif lang == 'el':
        s = re.sub(r'^(Περιφέρεια|Νομός|Περιφερειακή ενότητα)\s+', '', s)
    elif lang == 'hy':
        s = re.sub(r'\s+մարզ$', '', s)
    elif lang == 'ka':
        s = re.sub(r'\s+მხარე$', '', s)
    return s.strip()

LATIN_PREFIX = re.compile(r"^(provincia|province|región|region|regione|departamento|département|distrito|estado|"
                          r"comitatul|județul|judetul|condado|provinsi|daerah istimewa|daerah khusus ibukota|"
                          r"comunidad autónoma|kanton|canton|land|governorate|district|county)\s+"
                          r"(del |de |di |du |d'|of |della |dell'|dell’)?", re.I)
def short_latin(s):
    s = nfc(s)
    s2 = LATIN_PREFIX.sub('', s)
    s2 = re.sub(r'^(województwo|Județul|Judetul|Wilaya ya|Kaunti ya|Mkoa wa|Mestna občina|Občina|Raionul|Municipiul|Gmina)\s+', '', s2, flags=re.I)
    s2 = re.sub(r',\s*[A-Z][\w ]+$', '', s2)
    s2 = re.sub(r'\s+(rayonu|rayonu)$', '', s2)
    s2 = re.sub(r'\s+(ili|vármegye|megye|županija|County|Province|Region|District)$', '', s2)
    return s2.strip() or s

def similar(a, b):
    a, b = norm(a), norm(b)
    if not a or not b: return 0
    # longest common subsequence ratio
    prev = [0] * (len(b) + 1)
    for ca in a:
        cur = [0]
        for j, cb in enumerate(b):
            cur.append(prev[j] + 1 if ca == cb else max(prev[j + 1], cur[j]))
        prev = cur
    return 2 * prev[-1] / (len(a) + len(b))

# ---------------------------------------------------------------- curated overrides (English, native, type)
# English name overrides (plain A-Z, common English). Key = row id.
EN = {
 # Vietnam (34 units since 1 Jul 2025, Resolution 202/2025/QH15)
 5483:'An Giang',5484:'Bac Ninh',5485:'Ca Mau',5486:'Can Tho',5487:'Cao Bang',5488:'Da Nang',5489:'Dak Lak',5490:'Dien Bien',
 5491:'Dong Nai',5492:'Dong Thap',5493:'Gia Lai',5494:'Hanoi',5495:'Ha Tinh',5496:'Hai Phong',5497:'Ho Chi Minh City',5498:'Hung Yen',
 5499:'Khanh Hoa',5500:'Lai Chau',5501:'Lam Dong',5502:'Lang Son',5503:'Lao Cai',5504:'Nghe An',5505:'Ninh Binh',5506:'Phu Tho',
 5507:'Quang Ngai',5508:'Quang Ninh',5509:'Quang Tri',5510:'Son La',5511:'Tay Ninh',5512:'Thai Nguyen',5513:'Thanh Hoa',5514:'Hue',
 5515:'Tuyen Quang',5516:'Vinh Long',
 # China
 1031:'Hong Kong',1039:'Macau',
 # Indonesia
 2098:'Yogyakarta',2099:'Jakarta',2103:'West Java',2104:'Central Java',2105:'East Java',2107:'West Kalimantan',2108:'South Kalimantan',
 2109:'Central Kalimantan',2110:'East Kalimantan',2111:'North Kalimantan',2112:'Bangka Belitung Islands',2113:'Riau Islands',
 2117:'North Maluku',2119:'West Nusa Tenggara',2120:'East Nusa Tenggara',2123:'West Papua',2124:'Southwest Papua',2125:'Highland Papua',
 2126:'South Papua',2127:'Central Papua',2130:'West Sulawesi',2131:'South Sulawesi',2132:'Central Sulawesi',2133:'Southeast Sulawesi',
 2134:'North Sulawesi',2136:'West Sumatra',2137:'South Sumatra',2138:'North Sumatra',
 # Peru / Chile / Argentina / Mexico
 3612:'Metropolitan Lima',3595:'Ancash',
 1003:'Aysen',1005:'Arica and Parinacota',1009:'Araucania',1010:"O'Higgins",1013:'Magallanes',1016:'Santiago Metropolitan',
 429:'Buenos Aires City',
 2990:'Mexico City',2991:'Coahuila',2994:'State of Mexico',2999:'Michoacan',3013:'Veracruz',
 # Czech Republic (regions)
 1173:'South Bohemia',1174:'South Moravia',1176:'Karlovy Vary Region',1182:'Vysocina',1183:'Hradec Kralove',1187:'Liberec',
 1192:'Moravia-Silesia',1198:'Olomouc',1202:'Pardubice',1208:'Plzen',1212:'Prague',1222:'Central Bohemia',1231:'Usti nad Labem',
 1238:'Zlin',
 # France (regions)
 1579:'Burgundy-Franche-Comte',1580:'Brittany',1589:'Corsica',1608:'Grand Est',1629:'Reunion',1651:'Normandy',1653:'New Caledonia',
 1654:'Occitania',1659:'Pays de la Loire',1660:"Provence-Alpes-Cote d'Azur",1666:'Saint Barthelemy',
 # Kenya / Hungary / Belgium / Thailand
 2499:'Nairobi',1949:'Csongrad-Csanad',663:'Brussels-Capital',4714:'Phang Nga',4721:'Ayutthaya',
 # Morocco regions
 3166:'Oriental',
 # Spain / Germany
 4455:'Extremadura',
}
# Same-name pairs that are two real places, both kept: clear English names
PAIR_EN = {525: 'Lankaran', 526: 'Lankaran District', 550: 'Shaki', 551: 'Shaki District', 563: 'Yevlakh District', 564: 'Yevlakh',
 2453: 'Almaty Region', 2454: 'Almaty', 2539: 'Osh', 2540: 'Osh Region', 2556: 'Vientiane Province', 2557: 'Vientiane Prefecture',
 5449: 'Tashkent', 5450: 'Tashkent Region', 3215: 'Maputo Province', 3216: 'Maputo', 658: 'Minsk Region', 659: 'Minsk',
 3888: 'Altai Krai', 3889: 'Altai Republic', 3929: 'Moscow Oblast', 3930: 'Moscow',
 2572: 'Jelgava Municipality', 2573: 'Jelgava', 2587: 'Rezekne Municipality', 2588: 'Rezekne', 2601: 'Ventspils', 2602: 'Ventspils Municipality'}
EN.update(PAIR_EN)
PAIR_TYPE = {525: 'City', 550: 'City', 564: 'City', 2454: 'City', 2539: 'City', 5449: 'City', 3216: 'City', 659: 'City', 3930: 'City',
 2573: 'City', 2588: 'City', 2601: 'City', 526: 'District', 551: 'District', 563: 'District', 2572: 'Municipality', 2587: 'Municipality',
 2602: 'Municipality', 2557: 'Prefecture', 2556: 'Province', 2453: 'Region', 2540: 'Region', 5450: 'Region', 3215: 'Province',
 658: 'Region', 3888: 'Territory', 3889: 'Republic', 3929: 'Region'}
# Local names of the same-name pairs: the region keeps its region word so the two stay distinguishable
PAIR_NAT = {525: 'Lənkəran', 526: 'Lənkəran rayonu', 550: 'Şəki', 551: 'Şəki rayonu', 563: 'Yevlax rayonu', 564: 'Yevlax',
 2453: 'Алматы облысы', 2454: 'Алматы', 2539: 'Ош', 2540: 'Ош облусу', 2556: 'ແຂວງວຽງຈັນ', 2557: 'ນະຄອນຫຼວງວຽງຈັນ',
 5449: 'Toshkent', 5450: 'Toshkent viloyati', 3215: 'Província de Maputo', 3216: 'Maputo', 658: 'Мінская вобласць', 659: 'Мінск',
 3888: 'Алтайский край', 3889: 'Республика Алтай', 3929: 'Московская область', 3930: 'Москва',
 2572: 'Jelgavas novads', 2573: 'Jelgava', 2587: 'Rēzeknes novads', 2588: 'Rēzekne', 2601: 'Ventspils', 2602: 'Ventspils novads'}
# Native (local) name overrides, NFC, short form.
NAT = {
 5483:'An Giang',5484:'Bắc Ninh',5485:'Cà Mau',5486:'Cần Thơ',5487:'Cao Bằng',5488:'Đà Nẵng',5489:'Đắk Lắk',5490:'Điện Biên',
 5491:'Đồng Nai',5492:'Đồng Tháp',5493:'Gia Lai',5494:'Hà Nội',5495:'Hà Tĩnh',5496:'Hải Phòng',5497:'Hồ Chí Minh',5498:'Hưng Yên',
 5499:'Khánh Hòa',5500:'Lai Châu',5501:'Lâm Đồng',5502:'Lạng Sơn',5503:'Lào Cai',5504:'Nghệ An',5505:'Ninh Bình',5506:'Phú Thọ',
 5507:'Quảng Ngãi',5508:'Quảng Ninh',5509:'Quảng Trị',5510:'Sơn La',5511:'Tây Ninh',5512:'Thái Nguyên',5513:'Thanh Hóa',5514:'Huế',
 5515:'Tuyên Quang',5516:'Vĩnh Long',
 1031:'香港',1039:'澳门',1047:'台湾',1034:'内蒙古',1049:'西藏',1050:'新疆',1040:'宁夏',1025:'广西',
 2098:'Yogyakarta',2099:'Jakarta',
 3612:'Lima Metropolitana',1003:'Aysén',1016:'Región Metropolitana',1013:'Magallanes',1010:"O'Higgins",
 429:'Ciudad de Buenos Aires',2990:'Ciudad de México',2991:'Coahuila',2999:'Michoacán',3013:'Veracruz',2994:'Estado de México',
 2400:'京都',2390:'北海道',2419:'東京',2411:'大阪',
 4677:'กรุงเทพฯ',4713:'พัทยา',
 3524:'بيت لحم',3525:'دير البلح',3526:'غزة',3527:'الخليل',3528:'جنين',3529:'أريحا',3530:'القدس',3531:'خان يونس',3532:'نابلس',
 3533:'شمال غزة',3534:'قلقيلية',3535:'رفح',3536:'رام الله',3537:'سلفيت',3538:'طوباس',3539:'طولكرم',
 **PAIR_NAT,
 4402:'광주',4413:'전라남도',663:'Bruxelles-Capitale',4455:'Extremadura',665:'Vlaanderen',672:'Wallonie',1724:'Bremen',
}
# Place type by country (ISO2) for the top level, where the dataset's own type is not the local term.
TYPE_BY_COUNTRY = {
 'VN':'Province','JP':'Prefecture','TH':'Province','LK':'Province','ID':'Province','AR':'Province','CA':'Province','ZA':'Province',
 'TR':'Province','CR':'Province','US':'State','MX':'State','BR':'State','AU':'State','IT':'Region','FR':'Region','GR':'Region',
 'CL':'Region','PE':'Region','MA':'Region','TZ':'Region','NZ':'Region','EG':'Governorate','HR':'County','KE':'County','HU':'County',
 'BO':'Department','UY':'Department','CZ':'Region','PL':'Region','RO':'County','SI':'Municipality','AT':'State','DE':'State',
 'BG':'Province','NA':'Region','BW':'District','ZW':'Province','NL':'Province','BE':'Region',
}
TYPE_BY_ID = {
 5488:'Municipality',5494:'Municipality',5496:'Municipality',5497:'Municipality',5514:'Municipality',5486:'Municipality',
 1031:'SAR',1039:'SAR',1047:'Province',2419:'Prefecture',4677:'Municipality',4713:'City',
 2099:'Capital district',2098:'Province',3612:'Province',3600:'Region',
 429:'Capital district',2990:'Capital district',1212:'Region',1948:'Capital district',804:'Province',
 1722:'State',1724:'State',1725:'State',488:'State',5362:'Capital district',473:'Territory',475:'Territory',
 928:'Territory',930:'Territory',935:'Territory',663:'Region',1623:'Region',
 5352:'Territory',5365:'Territory',5390:'Territory',5401:'Territory',5402:'Territory',
 5555:'Province',5556:'Province',3854:'Municipality',4402:'City',4413:'Province',
 **{i:'Governorate' for i in range(3524,3540)},
 **PAIR_TYPE,
}
DS_TYPE = [  # dataset type (regex) -> place_type
 (r'city with county rights', 'City'), (r'popularate', 'District'), (r'local council|urban community', 'Municipality'), (r'autonomous sector', 'Region'), (r'special administrative region', 'SAR'), (r'autonomous region|autonomous province|autonomous okrug|autonomous district', 'Autonomous region'),
 (r'autonomous community', 'Autonomous community'), (r'republic', 'Republic'), (r'^governorate', 'Governorate'),
 (r'emirate', 'Emirate'), (r'prefecture', 'Prefecture'), (r'^state|federal state', 'State'), (r'province', 'Province'),
 (r'county', 'County'), (r'municipality|commune|borough|ward|council area|unitary authority|london borough', 'Municipality'),
 (r'district', 'District'), (r'division', 'Division'), (r'department', 'Department'), (r'parish', 'Parish'),
 (r'capital|federal territory', 'Capital district'), (r'administrative territory|union territory|territory|administered area', 'Territory'),
 (r'dependency|outlying|overseas|collectivity', 'Dependency'), (r'island|atoll|chain', 'Island'),
 (r'city|town|metropolis', 'City'), (r'oblast|region|zone|area|entity|country|canton|land|administration|economic', 'Region'),
]
def ds_type(t):
    t = (t or '').lower()
    for pat, v in DS_TYPE:
        if re.search(pat, t): return v
    return None

# ---------------------------------------------------------------- decisions
hide = {}       # id -> reason
convert = {c[0]: c for c in PC.CONVERT}
dec = {}

# Same-name rows in one country. None is an exact copy: each is a different unit in the dataset.
# Lower-level ones (districts, prefectures, municipalities...) are hidden by the top-level rule below;
# where both are top-level places (city + region), both stay shown with clear English names (PAIR_EN).
groups = collections.defaultdict(list)
for r in L3: groups[(r['parentId'], norm(r['nameEn']))].append(r['id'])
same_name = {i for ids in groups.values() if len(ids) > 1 for i in ids}

# mixed levels: dataset level 2 rows in a country that also has level 1 rows -> hide (unless converted)
lvl = {r['id']: (states[l3m[r['id']]]['level'] if l3m.get(r['id']) else None) for r in L3}
dstype = {r['id']: (states[l3m[r['id']]]['type'] if l3m.get(r['id']) else None) for r in L3}
bycountry = collections.defaultdict(list)
for r in L3: bycountry[r['parentId']].append(r['id'])
for cid, ids in bycountry.items():
    if any(lvl[i] == '1' for i in ids) and any(lvl[i] == '2' for i in ids):
        for i in ids:
            if lvl[i] == '2' and i not in convert and i not in hide:
                hide[i] = f'sub-level ({dstype[i]}) under a country that also has the top level'
for i in bycountry[107]:  # Indonesia island groups
    if dstype[i] == 'geographical unit' and i not in hide: hide[i] = 'island group, not a province'
for i in bycountry.get(46, []):
    if dstype[i] == 'geographical region': hide[i] = 'island group, not an administrative unit'
for i in (5355, 5356, 5357): hide[i] = 'US Armed Forces postal code, not a place'
for i in (1752, 1757): hide[i] = 'old Greek unit (replaced by the 13 regions)'
hide[5395] = 'stray Puerto Rico row placed directly under a continent (the country row #183 stays)'
# US territories: the level-3 copies under United States are hidden; the separate country rows stay
US_COPIES = {5352: 11, 5365: 94, 5390: 169, 5402: 251, 5401: 243}
for i, c in US_COPIES.items(): hide[i] = f'copy of the separate country row #{c} ({byid[c]["nameEn"]})'
# Hong Kong, Macau, Taiwan: only under China
HMT = {103: 1031, 133: 1039, 222: 1047}
for cid in HMT:
    for i in bycountry.get(cid, []): hide[i] = f'sub-division of {byid[cid]["nameEn"]}, which now lives only under China'
COUNTRY_HIDE = {c: f'{byid[c]["nameEn"]} is shown only under China (#{HMT[c]})' for c in HMT}
for i in convert: hide.pop(i, None)
for k, ids in groups.items():
    shown = [i for i in ids if i not in hide]
    if len(shown) > 1:
        assert all(i in PAIR_EN for i in shown), ('same-name rows both shown without clear names', ids)

flags = []
for r in L3:
    i = r['id']; cid = r['parentId']; cc = iso(cid)
    s = states.get(l3m.get(i)) if l3m.get(i) else None
    lang = NONLATIN.get(cc) or LATIN.get(cc) or 'en'
    # English
    if i in convert: en = convert[i][1]
    elif i in EN: en = EN[i]
    else:
        en = ascii_fold(r['nameEn'])
        en = re.sub(r', (Principality|Province|Region|State) of$', '', en)
        if cc == 'HU' and en.endswith(' County') and not any(norm(byid[j]['nameEn']) == norm(en[:-7]) for j in bycountry[cid]):
            en = en[:-7]
    en = re.sub(r'\s*\(EH(-partial)?\)', '', en)  # Western Sahara notes in the source data: neutral plain names
    en = re.sub(r'\s+', ' ', en).strip()
    assert all(32 <= ord(ch) < 127 for ch in en), (i, en)
    # Native
    src = None
    if i in convert: nat, src = convert[i][2], 'curated'
    elif i in NAT: nat, src = NAT[i], 'curated'
    else:
        wdl = (wd.get((s or {}).get('wikiDataId') or '') or {})
        wnat = (wdl.get('nat') or {}).get(lang) if isinstance(wdl.get('nat'), dict) else None
        dsn = (s or {}).get('native')
        nat = None
        if lang in SCRIPT:
            order = ((dsn, 'dataset'), (wnat, 'wikidata')) if lang in DATASET_FIRST else ((wnat, 'wikidata'), (dsn, 'dataset'))
            for cand, sname in order:
                if cand and re.search(SCRIPT[lang], cand):
                    nat, src = short_native(cand, lang), sname; break
            if not nat:
                nat, src = r['name'], 'fallback-live'
                flags.append((i, 'no native-script name found; kept current name'))
        elif lang == 'en':
            nat, src = r['name'], 'live'
        else:
            cands = []
            if wnat: cands.append((short_latin(wnat), 'wikidata'))
            if dsn and not re.search(r'[^\u0000-ɏḀ-ỿ’\' .,()\-–]', dsn): cands.append((short_latin(dsn), 'dataset'))
            cands.append((r['name'], 'live'))
            for cand, sname in cands:
                if sname != 'dataset' or similar(cand, r['name']) >= 0.5 or similar(cand, en) >= 0.5:
                    nat, src = cand, sname; break
            if not nat: nat, src = r['name'], 'live'
    nat = nfc(re.sub(r'\s*\(EH(-partial|-جزئي)?\)', '', nat))
    # Type
    if i in convert: pt = 'City'
    elif i in TYPE_BY_ID: pt = TYPE_BY_ID[i]
    else:
        dt = ds_type(dstype.get(i))
        if lvl.get(i) == '1' and cc in TYPE_BY_COUNTRY and dt not in ('City', 'Capital district', 'Autonomous region', 'SAR', 'Territory', 'Dependency', 'Republic'):
            pt = TYPE_BY_COUNTRY[cc]
        else:
            pt = dt or TYPE_BY_COUNTRY.get(cc) or 'Region'
            if not dt: flags.append((i, f'type unknown in dataset ({dstype.get(i)}); set {pt}'))
    dec[i] = dict(id=i, country_id=cid, country=byid[cid]['nameEn'] if cid in byid else '?', old_name=r['name'], old_name_en=r['nameEn'],
                  name=nat, name_en=en, place_type=pt, admin_parent_id=convert[i][3] if i in convert else None,
                  action='hide' if i in hide else ('convert' if i in convert else 'keep'), reason=hide.get(i, ''), native_source=src)

# ---------------------------------------------------------------- continent moves
MOVES = []
def mv(ids, to, why):
    for c in ids: MOVES.append((c, to, why))
mv([14,16,19,25,33,47,61,92,93,100,114,142,152,190,191,193,194,195,205,226,232,236,250,251], 'Central America',
   'Caribbean island: the site files the Caribbean (Cuba, Dominican Republic, Puerto Rico) under Central America')
mv([91], 'North America', 'Greenland is geographically North American; the site has a North America continent')
mv([30, 192], 'North America', 'North Atlantic territory next to Canada / US, not South America')
mv([243], 'Australia & Oceania', 'Pacific islands (Wake, Midway, Baker...), not South America')
mv([54, 248], 'South America', 'South American country')
mv([10, 233, 129], 'North Africa & Middle East', 'North African country, next to Morocco and Egypt')
mv([111, 174, 126, 221, 109, 108, 199, 122, 23, 184, 240, 254], 'North Africa & Middle East', 'Middle East state')

def slug(s):
    s = ud.normalize('NFKD', s or ''); s = ''.join(ch for ch in s if not ud.combining(ch)).lower()
    s = s.replace('&', ' '); s = re.sub(r'[^a-z0-9]+', '-', s); return s.strip('-')
def slug_new(s):
    s = ''.join(SPECIAL.get(ch, ch) for ch in (s or '') if ch not in "'’‘ʼ`´")
    s = ud.normalize('NFKD', s); s = ''.join(ch for ch in s if not ud.combining(ch)).lower()
    s = s.replace('&', ' '); s = re.sub(r'[^a-z0-9]+', '-', s); return s.strip('-')
moves_out = []
contname = {v: k for k, v in CONT.items()}
for c, to, why in MOVES:
    r = byid[c]; old = byid[r['parentId']]['nameEn']
    moves_out.append(dict(id=c, country=r['nameEn'], old_continent=old, new_continent=to, reason=why,
                          old_url=f"/destinations/{slug(old)}/{slug(r['nameEn'])}", new_url=f"/destinations/{slug(to)}/{slug(r['nameEn'])}"))

# ---------------------------------------------------------------- new places
new_places = []
for cid, en, nat, pt, prov in PC.PLACES:
    assert cid in CTRY, (cid, en)
    if prov is not None:
        assert byid[prov]['parentId'] == cid, (en, prov)
        assert prov not in hide, (en, prov, hide.get(prov))
    assert all(32 <= ord(ch) < 127 for ch in en), en
    new_places.append(dict(country_id=cid, country=CTRY[cid]['nameEn'], name_en=en, name=nfc(nat), place_type=pt, admin_parent_id=prov,
                           province=dec[prov]['name_en'] if prov else ''))
keys = collections.Counter((p['country_id'], p['name_en']) for p in new_places)
assert not [k for k, v in keys.items() if v > 1], [k for k, v in keys.items() if v > 1]
for cid, i in [(dec[i]['country_id'], i) for i in convert]:
    assert not any(p['country_id'] == cid and p['name_en'] == dec[i]['name_en'] for p in new_places), dec[i]['name_en']

json.dump(dict(dec=dec, moves=moves_out, new=new_places, flags=flags, country_hide=COUNTRY_HIDE, hmt=HMT),
          open('out/decisions.json', 'w'), ensure_ascii=False, indent=1)

# ---------------------------------------------------------------- SQL
def q(s):
    if s is None: return 'NULL'
    return "'" + str(s).replace('\\', '\\\\').replace("'", "''") + "'"
L = []
w = L.append
w("""-- ----------------------------------------------------------------------------
-- Destination geography, step 2 of 3: DATA (holidays_destination and links to it)
-- Generated by script/sql/geography/README.md from the live public destination tree (14 Dec 2026),
-- the countries-states-cities dataset (dr5hn) and Wikidata labels. Do not edit by hand.
--
-- Needs 01_destination_schema.sql first. Safe to run more than once (every change checks first).
-- First run saves the old state in holidays_destination_geo_backup (and the itinerary / tag
-- backups below); 02_destination_data_rollback.sql puts it back.
-- Nothing is deleted. Rows are hidden (status 0), and a row is NOT hidden while an itinerary day,
-- country page content or a Popular/Featured entry still points at it (03_repoint_checks.sql lists those).
-- ----------------------------------------------------------------------------
SET NAMES utf8mb4;

-- Stop here if the schema step was not run (the next SELECT fails on a missing column)
SELECT `place_type`, `admin_parent_id`, `slug` FROM `holidays_destination` LIMIT 0;

CREATE TABLE IF NOT EXISTS `holidays_destination_geo_backup` (
  `id` bigint NOT NULL, `name` varchar(255) NULL, `name_en` varchar(255) NULL, `parent_id` bigint NULL,
  `level` bigint NULL, `status` bigint NULL, `place_type` varchar(32) NULL, `admin_parent_id` bigint NULL,
  `backed_up_at` datetime NOT NULL, PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Destination rows before the 2026-12 geography migration';
CREATE TABLE IF NOT EXISTS `holidays_destination_geo_added` (
  `id` bigint NOT NULL, `added_at` datetime NOT NULL, PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='City/Area rows added by the 2026-12 geography migration';
CREATE TABLE IF NOT EXISTS `holidays_tour_itinerary_geo_backup` (
  `id` bigint NOT NULL, `from_destination_id` int NULL, `to_destination_id` int NULL, PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Itinerary From/To before the 2026-12 geography migration';
CREATE TABLE IF NOT EXISTS `holidays_destination_tag_rel_geo_backup` (
  `id` bigint NOT NULL, `destination_id` bigint NULL, PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Popular/Featured links before the 2026-12 geography migration';

-- Snapshot once: only when the backup is still empty, so a second run never overwrites it
INSERT INTO `holidays_destination_geo_backup`
SELECT `id`, `name`, `name_en`, `parent_id`, `level`, `status`, `place_type`, `admin_parent_id`, NOW()
FROM `holidays_destination`
WHERE (SELECT COUNT(*) FROM `holidays_destination_geo_backup`) = 0;

START TRANSACTION;
""")
w("-- 1. Level-3 names (English plain A-Z, local name in native script) and place types: %d rows" % len(dec))
for i in sorted(dec):
    d = dec[i]
    w(f"UPDATE `holidays_destination` SET `name_en` = {q(d['name_en'])}, `name` = {q(d['name'])}, `place_type` = {q(d['place_type'])}"
      + (f", `admin_parent_id` = {d['admin_parent_id']}" if d['admin_parent_id'] else '') + f" WHERE `id` = {i} AND `level` = 3;")
w("\n-- 2. Continent fixes: %d countries move (English names unchanged; the website redirects old URLs)" % len(moves_out))
for m_ in moves_out:
    w(f"UPDATE `holidays_destination` SET `parent_id` = {CONT[m_['new_continent']]} WHERE `id` = {m_['id']} AND `level` = 2; -- {m_['country']}: {m_['old_continent']} -> {m_['new_continent']}")
w("""
-- 3. Hong Kong, Macau, Taiwan: re-point everything from the separate country rows (and their sub-divisions)
--    to the rows under China, before those country rows are hidden.""")
for c, t in HMT.items():
    w(f"""INSERT IGNORE INTO `holidays_tour_itinerary_geo_backup` (`id`, `from_destination_id`, `to_destination_id`)
SELECT `id`, `from_destination_id`, `to_destination_id` FROM `holidays_tour_itinerary`
WHERE `from_destination_id` IN (SELECT `id` FROM `holidays_destination` WHERE `id` = {c} OR `parent_id` = {c})
   OR `to_destination_id` IN (SELECT `id` FROM `holidays_destination` WHERE `id` = {c} OR `parent_id` = {c});
UPDATE `holidays_tour_itinerary` SET `from_destination_id` = {t}
WHERE `from_destination_id` IN (SELECT `id` FROM `holidays_destination` WHERE `id` = {c} OR `parent_id` = {c});
UPDATE `holidays_tour_itinerary` SET `to_destination_id` = {t}
WHERE `to_destination_id` IN (SELECT `id` FROM `holidays_destination` WHERE `id` = {c} OR `parent_id` = {c});
-- Popular / Featured: move to China (#51) unless China already has that same tag
INSERT IGNORE INTO `holidays_destination_tag_rel_geo_backup` (`id`, `destination_id`)
SELECT `id`, `destination_id` FROM `holidays_destination_tag_rel` WHERE `destination_id` = {c};
UPDATE `holidays_destination_tag_rel` r SET r.`destination_id` = 51
WHERE r.`destination_id` = {c}
  AND NOT EXISTS (SELECT 1 FROM (SELECT `destination_id`, `dict_value` FROM `holidays_destination_tag_rel`) x
                  WHERE x.`destination_id` = 51 AND x.`dict_value` = r.`dict_value`);""")
w("""
-- 3b. US territories: the level-3 copies under United States are hidden; re-point what uses them to the
--     separate country rows (Guam, American Samoa, Northern Mariana Islands, US Virgin Islands,
--     US Minor Outlying Islands).""")
for c, t in US_COPIES.items():
    w(f"""INSERT IGNORE INTO `holidays_tour_itinerary_geo_backup` (`id`, `from_destination_id`, `to_destination_id`)
SELECT `id`, `from_destination_id`, `to_destination_id` FROM `holidays_tour_itinerary` WHERE `from_destination_id` = {c} OR `to_destination_id` = {c};
UPDATE `holidays_tour_itinerary` SET `from_destination_id` = {t} WHERE `from_destination_id` = {c};
UPDATE `holidays_tour_itinerary` SET `to_destination_id` = {t} WHERE `to_destination_id` = {c};
INSERT IGNORE INTO `holidays_destination_tag_rel_geo_backup` (`id`, `destination_id`)
SELECT `id`, `destination_id` FROM `holidays_destination_tag_rel` WHERE `destination_id` = {c};
UPDATE `holidays_destination_tag_rel` r SET r.`destination_id` = {t}
WHERE r.`destination_id` = {c}
  AND NOT EXISTS (SELECT 1 FROM (SELECT `destination_id`, `dict_value` FROM `holidays_destination_tag_rel`) x
                  WHERE x.`destination_id` = {t} AND x.`dict_value` = r.`dict_value`);""")
w("\n-- 4. Sub-level rows that are real tourist cities become City rows under their region: %d rows (names/types set in step 1)" % len(convert))
w("\n-- 5. New City / Area rows: %d (parent = country, admin_parent_id = province). Skipped when already there." % len(new_places))
for p in new_places:
    w(f"""INSERT INTO `holidays_destination` (`name`, `name_en`, `parent_id`, `level`, `place_type`, `admin_parent_id`, `sort`, `status`, `create_time`, `update_time`)
SELECT {q(p['name'])}, {q(p['name_en'])}, {p['country_id']}, 3, {q(p['place_type'])}, {p['admin_parent_id'] or 'NULL'}, 0, 1, NOW(), NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `holidays_destination` WHERE `parent_id` = {p['country_id']} AND `name_en` = {q(p['name_en'])} AND `place_type` IN ('City', 'Area') AND `deleted_at` IS NULL);""")
w("""INSERT IGNORE INTO `holidays_destination_geo_added` (`id`, `added_at`)
SELECT d.`id`, NOW() FROM `holidays_destination` d
WHERE d.`level` = 3 AND d.`place_type` IN ('City', 'Area')
  AND NOT EXISTS (SELECT 1 FROM `holidays_destination_geo_backup` b WHERE b.`id` = d.`id`);""")
hide_ids = sorted(hide)
w("""
-- The rows this migration hides, with the reason (03_repoint_checks.sql uses it)
CREATE TABLE IF NOT EXISTS `holidays_destination_geo_hide_list` (
  `id` bigint NOT NULL, `reason` varchar(255) NULL, PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Rows the 2026-12 geography migration hides';
DELETE FROM `holidays_destination_geo_hide_list`;""")
hl = sorted(list(hide.items()) + list(COUNTRY_HIDE.items()))
for k in range(0, len(hl), 300):
    w("INSERT IGNORE INTO `holidays_destination_geo_hide_list` (`id`, `reason`) VALUES " + ', '.join(f"({i}, {q(r)})" for i, r in hl[k:k+300]) + ';')
w("\n-- 6. Hide (status 0) wrong-level rows, US territory copies, US Armed Forces, stray Puerto Rico, and the HK/Macau/Taiwan rows: %d level-3 + %d country rows." % (len(hide_ids), len(COUNTRY_HIDE)))
w("--    A row stays shown while anything still points at it; 03_repoint_checks.sql lists those.")
guard = """  AND d.`status` <> 0
  AND NOT EXISTS (SELECT 1 FROM `holidays_tour_itinerary` i WHERE i.`from_destination_id` = d.`id` OR i.`to_destination_id` = d.`id`)
  AND NOT EXISTS (SELECT 1 FROM `holidays_destination_page_content` p WHERE p.`destination_id` = d.`id`)
  AND NOT EXISTS (SELECT 1 FROM `holidays_destination_tag_rel` t WHERE t.`destination_id` = d.`id`);"""
for k in range(0, len(hide_ids), 200):
    w(f"UPDATE `holidays_destination` d SET d.`status` = 0\nWHERE d.`id` IN ({', '.join(map(str, hide_ids[k:k+200]))})\n" + guard)
w("-- Hong Kong, Macau, Taiwan country rows. Their page content (if any) stays on the hidden row and is no longer shown,")
w("-- so these three are hidden even when page content exists; itineraries and tags were re-pointed in step 3.")
w(f"""UPDATE `holidays_destination` d SET d.`status` = 0
WHERE d.`id` IN ({', '.join(map(str, COUNTRY_HIDE))}) AND d.`level` = 2 AND d.`status` <> 0
  AND NOT EXISTS (SELECT 1 FROM `holidays_tour_itinerary` i WHERE i.`from_destination_id` = d.`id` OR i.`to_destination_id` = d.`id`);""")
w("""
COMMIT;

-- Summary (should match the PR description)
SELECT 'hidden by this migration' AS what, COUNT(*) AS n FROM `holidays_destination` d JOIN `holidays_destination_geo_backup` b ON b.`id` = d.`id` WHERE b.`status` = 1 AND d.`status` = 0
UNION ALL SELECT 'added City/Area rows', COUNT(*) FROM `holidays_destination_geo_added`
UNION ALL SELECT 'countries on a new continent', COUNT(*) FROM `holidays_destination` d JOIN `holidays_destination_geo_backup` b ON b.`id` = d.`id` WHERE d.`level` = 2 AND d.`parent_id` <> b.`parent_id`
UNION ALL SELECT 'level-3 rows with a changed name', COUNT(*) FROM `holidays_destination` d JOIN `holidays_destination_geo_backup` b ON b.`id` = d.`id` WHERE d.`level` = 3 AND (BINARY d.`name` <> BINARY b.`name` OR BINARY d.`name_en` <> BINARY b.`name_en`)
UNION ALL SELECT 'itinerary days re-pointed (HK/Macau/Taiwan, US territories)', COUNT(*) FROM `holidays_tour_itinerary_geo_backup`;
""")
open('out/02_destination_data.sql', 'w').write('\n'.join(L) + '\n')

R = []
R.append("""-- ----------------------------------------------------------------------------
-- Rollback of 02_destination_data.sql: puts names, types, parents, status, itinerary From/To and
-- Popular/Featured links back as they were before the first run. City/Area rows the migration added
-- are deleted only when nothing points at them; otherwise they are hidden and listed.
-- Safe to run more than once. The backup tables are kept (drop them by hand when no longer needed).
-- ----------------------------------------------------------------------------
SET NAMES utf8mb4;
START TRANSACTION;

UPDATE `holidays_tour_itinerary` i JOIN `holidays_tour_itinerary_geo_backup` b ON b.`id` = i.`id`
SET i.`from_destination_id` = b.`from_destination_id`, i.`to_destination_id` = b.`to_destination_id`;

UPDATE `holidays_destination_tag_rel` t JOIN `holidays_destination_tag_rel_geo_backup` b ON b.`id` = t.`id`
SET t.`destination_id` = b.`destination_id`;

UPDATE `holidays_destination` d JOIN `holidays_destination_geo_backup` b ON b.`id` = d.`id`
SET d.`name` = b.`name`, d.`name_en` = b.`name_en`, d.`parent_id` = b.`parent_id`, d.`status` = b.`status`,
    d.`place_type` = b.`place_type`, d.`admin_parent_id` = b.`admin_parent_id`;

-- Added rows still used by an itinerary day (e.g. re-pointed after the migration): hide and list them
SELECT d.`id`, d.`name_en`, 'added row still used - hidden, not deleted' AS note FROM `holidays_destination` d
JOIN `holidays_destination_geo_added` a ON a.`id` = d.`id`
WHERE EXISTS (SELECT 1 FROM `holidays_tour_itinerary` i WHERE i.`from_destination_id` = d.`id` OR i.`to_destination_id` = d.`id`);
UPDATE `holidays_destination` d JOIN `holidays_destination_geo_added` a ON a.`id` = d.`id` SET d.`status` = 0;
DELETE d FROM `holidays_destination` d JOIN `holidays_destination_geo_added` a ON a.`id` = d.`id`
WHERE NOT EXISTS (SELECT 1 FROM `holidays_tour_itinerary` i WHERE i.`from_destination_id` = d.`id` OR i.`to_destination_id` = d.`id`)
  AND NOT EXISTS (SELECT 1 FROM `holidays_destination_tag_rel` t WHERE t.`destination_id` = d.`id`)
  AND NOT EXISTS (SELECT 1 FROM `holidays_destination_page_content` p WHERE p.`destination_id` = d.`id`);
DELETE a FROM `holidays_destination_geo_added` a WHERE NOT EXISTS (SELECT 1 FROM `holidays_destination` d WHERE d.`id` = a.`id`);

COMMIT;
""")
open('out/02_destination_data_rollback.sql', 'w').write('\n'.join(R))

# CSVs
with open('out/level3_changes.csv', 'w', newline='') as f:
    cw = csv.writer(f); cw.writerow(['id', 'country', 'action', 'reason', 'old_name_en', 'new_name_en', 'old_name', 'new_name', 'place_type', 'in_province_id', 'native_source'])
    for i in sorted(dec):
        d = dec[i]; cw.writerow([i, d['country'], d['action'], d['reason'], d['old_name_en'], d['name_en'], d['old_name'], d['name'], d['place_type'], d['admin_parent_id'] or '', d['native_source']])
with open('out/new_places.csv', 'w', newline='') as f:
    cw = csv.writer(f); cw.writerow(['country', 'name_en', 'name', 'type', 'in_province_id', 'in_province'])
    for p in new_places: cw.writerow([p['country'], p['name_en'], p['name'], p['place_type'], p['admin_parent_id'] or '', p['province']])
with open('out/continent_moves.csv', 'w', newline='') as f:
    cw = csv.writer(f); cw.writerow(['id', 'country', 'old_continent', 'new_continent', 'old_url', 'new_url', 'reason'])
    for m_ in moves_out: cw.writerow([m_['id'], m_['country'], m_['old_continent'], m_['new_continent'], m_['old_url'], m_['new_url'], m_['reason']])

renamed = sum(1 for d in dec.values() if d['name'] != d['old_name'] or d['name_en'] != d['old_name_en'])
print('level3', len(dec), 'renamed', renamed, 'hidden L3', len(hide), 'hidden countries', len(COUNTRY_HIDE), 'converted', len(convert),
      'new', len(new_places), 'moves', len(moves_out), 'flags', len(flags))
print(collections.Counter(d['place_type'] for d in dec.values() if d['action'] != 'hide').most_common())
print(collections.Counter(d['native_source'] for d in dec.values()).most_common())
print(collections.Counter(v.split(' (')[0].split(' of')[0] for v in hide.values()).most_common())
