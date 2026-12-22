"""依 RudyMap 樣式檔的規則, 求出一條線在健行模式, 指定縮放下的線條 (顏色, 線寬, 虛線, 線端)."""
import xml.etree.ElementTree as ET,sys,json,collections
R=ET.parse('MOI_OSM.xml').getroot();S=lambda t:t.split('}')[-1]
menu=next(x for x in R if S(x.tag)=='stylemenu');layers={l.get('id'):l for l in menu}
CATS=set()
def add(l):
    for c in l:
        if S(c.tag)=='cat':CATS.add(c.get('id'))
add(layers['elmt-hiking'])
for c in layers['elmt-hiking']:
    if S(c.tag)=='overlay' and layers[c.get('id')].get('enabled')=='true':add(layers[c.get('id')])
def match(e,t,closed):
    if e.get('e') not in(None,'any','way'):return False
    if e.get('closed') in('yes','no') and (e.get('closed')=='yes')!=closed:return False
    ks=e.get('k').split('|');vs=e.get('v').split('|')
    if '~' in vs:
        rest=[v for v in vs if v!='~']
        return not any(k in t for k in ks) or any(t.get(k) in rest for k in ks)
    if ks==['*'] and vs==['*']:return True
    if ks==['*']:return any(v in vs for v in t.values())
    if vs==['*']:return any(k in t for k in ks)
    return any(t.get(k) in vs for k in ks)
def lines(t,z,closed=False,what=('line',)):
    out=[]
    def go(e):
        for c in e:
            g=S(c.tag)
            if c.get('cat') and c.get('cat') not in CATS:continue
            if g=='rule':
                if int(c.get('zoom-min',0))<=z<=int(c.get('zoom-max',127)) and match(c,t,closed):go(c)
            elif g in what:out.append(tuple(sorted((k,v) for k,v in c.attrib.items() if k not in('cat',))))
    go(R);return out
if __name__=='__main__':
    print(sorted(CATS))
    z=int(sys.argv[1]);c=collections.Counter();ex={}
    for l in open('raw.jsonl'):
        o=json.loads(l);t=o['t']
        if o['k']!='w' or not('highway' in t or t.get('railway')=='rail') or t.get('area')=='yes':continue
        s=tuple(lines(t,z));k=(t.get('highway') or 'rail',s);c[k]+=1;ex.setdefault(k,t)
    for (h,s),n in sorted(c.items(),key=lambda x:(x[0][0],-x[1])):
        if n<6:continue
        print('\n##',h,n,{k:v for k,v in ex[(h,s)].items() if k not in('highway','name')})
        for q in s:print('   ',' '.join(f'{k}={v}' for k,v in q))
