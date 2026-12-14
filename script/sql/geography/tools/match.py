import json,unicodedata as u,collections,re
rows=json.load(open('live/flat.json'))
st=json.load(open('dl/states.json')); co=json.load(open('dl/countries.json'))
byid={r['id']:r for r in rows}
cont=[r for r in rows if r['level']==1]; ctry=[r for r in rows if r['level']==2]; l3=[r for r in rows if r['level']==3]
def norm(s): return re.sub(r'[^a-z0-9]','',u.normalize('NFKD',s).encode('ascii','ignore').decode().lower())
cmap={}
coby={norm(c['name']):c for c in co}
alias={}
for c in ctry:
  m=coby.get(norm(c['nameEn']))
  if not m:
    for x in co:
      if norm(c['nameEn']) in [norm(t) for t in x.get('translations',{}).values()] or norm(c['nameEn'])==norm(x.get('native') or ''): m=x;break
  cmap[c['id']]=m
print('unmatched countries',[c['nameEn'] for c in ctry if not cmap[c['id']]])
stc=collections.defaultdict(list)
for s in st: stc[s['country_id']].append(s)
um=0;res={}
for r in l3:
  c=cmap.get(r['parentId'])
  if not c: res[r['id']]=None;um+=1;continue
  cand=[s for s in stc[c['id']] if s['name']==r['nameEn']] or [s for s in stc[c['id']] if norm(s['name'])==norm(r['nameEn'])]
  res[r['id']]=cand[0] if len(cand)>=1 else None
  if not cand: um+=1
print('l3',len(l3),'unmatched',um)
json.dump({k:(v and v['id']) for k,v in res.items()},open('l3match.json','w'))
json.dump({k:(v and v['id']) for k,v in cmap.items()},open('cmatch.json','w'))
bad=collections.Counter(byid[r['parentId']]['nameEn'] if r['parentId'] in byid else '?' for r in l3 if not res[r['id']])
print(bad.most_common(40))
