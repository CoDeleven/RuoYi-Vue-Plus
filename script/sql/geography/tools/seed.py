import json, glob
rows = json.load(open('live/flat.json'))
def q(s):
    if s is None: return 'NULL'
    return "'" + str(s).replace('\\', '\\\\').replace("'", "''") + "'"
L = ['SET NAMES utf8mb4;', 'SET FOREIGN_KEY_CHECKS=0;']
for t in ['holidays_destination', 'holidays_tour', 'holidays_tour_itinerary', 'holidays_destination_page_content', 'holidays_destination_tag_rel', 'holidays_tour_search', 'holidays_departure', 'holidays_tour_tag_rel']:
    L.append(f'TRUNCATE TABLE `{t}`;')
vals = [f"({r['id']},{q(r['name'])},{q(r['nameEn'])},{r['parentId']},{r['level']},{r['sort'] or 0},1)" for r in rows]
for k in range(0, len(vals), 500):
    L.append('INSERT INTO holidays_destination (id,name,name_en,parent_id,level,sort,status) VALUES ' + ','.join(vals[k:k+500]) + ';')
# name -> id lookup: countries first, then level-3
c_by = {r['nameEn']: r['id'] for r in rows if r['level'] == 2}
l3_by = {}
for r in rows:
    if r['level'] == 3: l3_by.setdefault(r['name'], r['id'])
iid = 1; unresolved = []
for f in sorted(glob.glob('old/tours/*.json')):
    t = json.load(open(f))['data']
    L.append(f"INSERT INTO holidays_tour (id,code,name,status,base_price,sale_price,duration_days,currency,sort_order) VALUES ({t['id']},{q(t['code'])},{q(t['name'])},1,{t.get('basePrice') or 0},{t.get('salePrice') or 'NULL'},{t.get('durationDays') or 0},{q(t.get('currency'))},0);")
    ids = []
    for n in t['destinations']:
        x = c_by.get(n) or l3_by.get(n)
        if x: ids.append(x)
        else: unresolved.append((t['code'], n))
    days = t.get('itineraryList') or [{}]
    for k, d in enumerate(days):
        dest = ids[min(k * len(ids) // max(len(days), 1), len(ids) - 1)] if ids else None
        L.append(f"INSERT INTO holidays_tour_itinerary (id,tour_id,day_number,title,from_destination_id,to_destination_id) VALUES ({iid},{t['id']},{k+1},{q(d.get('title'))},{dest or 'NULL'},{dest or 'NULL'});")
        iid += 1
# LOCAL TEST ONLY: one synthetic tour on Hong Kong (country row) + Featured tag on Macau, to prove the re-pointing
L.append("INSERT INTO holidays_tour (id,code,name,status,base_price,duration_days,sort_order) VALUES (900001,'ZZHKTEST','LOCAL TEST ONLY - Hong Kong stopover',1,100,2,0);")
L.append(f"INSERT INTO holidays_tour_itinerary (id,tour_id,day_number,title,from_destination_id,to_destination_id) VALUES ({iid},900001,1,'HONG KONG',103,103),({iid+1},900001,2,'MACAU',133,1031);")
pid = 1
for f in sorted(glob.glob('live/pages/*.json')):
    d = json.load(open(f)).get('data') or {}
    pc = d.get('pageContent')
    if not pc: continue
    L.append(f"INSERT INTO holidays_destination_page_content (id,destination_id,cities_json,highlights_json,introduction_json,status) VALUES ({pid},{d['id']},{q(json.dumps(pc.get('cities') or [], ensure_ascii=False))},{q(json.dumps(pc.get('highlights') or [], ensure_ascii=False))},{q(json.dumps(pc.get('introduction') or [], ensure_ascii=False))},1);")
    pid += 1
tid = 1
for f, v in (('popular', '1'), ('featured', '2')):
    for k, x in enumerate(json.load(open(f'live/{f}.json'))['data']):
        L.append(f"INSERT INTO holidays_destination_tag_rel (id,destination_id,dict_value,sort_order) VALUES ({tid},{x['id']},'{v}',{k});"); tid += 1
L.append(f"INSERT INTO holidays_destination_tag_rel (id,destination_id,dict_value,sort_order) VALUES ({tid},133,'2',9); -- LOCAL TEST ONLY")
L.append('SET FOREIGN_KEY_CHECKS=1;')
open('seed.sql', 'w').write('\n'.join(L) + '\n')
print('itinerary days', iid + 1, 'unresolved', unresolved[:20], len(unresolved))
