"""Snapshot of what the website sees, from a LOCAL backend: per country 'N tours' (tour_counts) and the
country filter result (tours/list destinationId=country -> total), plus available_tree, a few searches and
tour-card destination texts."""
import json, sys, urllib.request, urllib.parse
BASE = sys.argv[1]; OUT = sys.argv[2]
def get(path, **params):
    u = BASE + path + ('?' + urllib.parse.urlencode(params, doseq=True) if params else '')
    return json.load(urllib.request.urlopen(u, timeout=60))
def post(path, body):
    r = urllib.request.Request(BASE + path, data=json.dumps(body).encode(), headers={'Content-Type': 'application/json'})
    return json.load(urllib.request.urlopen(r, timeout=60))
rows = json.load(open('live/flat.json'))
cids = [r['id'] for r in rows if r['level'] == 2]
counts = {}
for k in range(0, len(cids), 60):
    counts.update(get('/api/v1/destination/tour_counts', countryIds=cids[k:k+60])['data'])
flt = {}
for c in cids:
    d = post('/api/v1/tours/list', {'pageNum': 1, 'pageSize': 200, 'destinationId': c})['data']
    flt[str(c)] = sorted(t['code'] for t in d['rows'])
tree = get('/api/v1/destination/available_tree')['data']
avail = {c['nameEn']: sorted(k['nameEn'] for k in c.get('children') or []) for c in tree}
search = {}
for kw in ['Hanoi', 'Nha Trang', 'Guilin', "Xi'an", 'Hue', 'Shenzhen', 'Hong Kong', 'Florence']:
    d = post('/api/v1/tours/list', {'pageNum': 1, 'pageSize': 200, 'keyword': kw})['data']
    search[kw] = sorted(t['code'] for t in d['rows'])
cards = {}
d = post('/api/v1/tours/list', {'pageNum': 1, 'pageSize': 300})['data']
for t in d['rows']:
    if t['code'] in ('VNHG', 'VNND', 'VNSD', 'SZTE', 'ZZHKTEST'): cards[t['code']] = t.get('destinations')
qd = {n: (get('/api/v1/destination/query_destination', destinationNameEn=n)['data'] or {}).get('id') for n in ['Vietnam', 'China', 'Hong Kong S.A.R.', 'Taiwan', 'Greenland', 'Colombia']}
json.dump(dict(counts=counts, filter=flt, avail=avail, search=search, cards=cards, query_destination=qd,
               popular=[x['nameEn'] for x in get('/api/v1/destination/popular')['data']],
               featured=[x['nameEn'] for x in get('/api/v1/destination/featured')['data']]),
          open(OUT, 'w'), ensure_ascii=False, indent=1)
print('ok', sum(1 for v in counts.values() if v), 'countries with tours')
