"""把擷取的向量資料整理為區域平面座標的線與點. 座標為 TWD97 二度分帶減去原點, 單位 0.1 公尺."""
import json,math,collections,pickle,struct
E0,N0=334800.0,2773900.0; LO,HI=-3000.0,9000.0
A=6378137.0;F=1/298.257222101;K0=.9999;E2=F*(2-F);EP2=E2/(1-E2)
def tm(lat,lon):
    p=math.radians(lat);l=math.radians(lon-121);n=A/math.sqrt(1-E2*math.sin(p)**2);t=math.tan(p)**2;c=EP2*math.cos(p)**2;a=l*math.cos(p)
    e4=E2*E2;e6=e4*E2
    m=A*((1-E2/4-3*e4/64-5*e6/256)*p-(3*E2/8+3*e4/32+45*e6/1024)*math.sin(2*p)+(15*e4/256+45*e6/1024)*math.sin(4*p)-(35*e6/3072)*math.sin(6*p))
    x=K0*n*(a+(1-t+c)*a**3/6+(5-18*t+t*t+72*c-58*EP2)*a**5/120)+250000
    y=K0*(m+n*math.tan(p)*(a*a/2+(5-t+9*c+4*c*c)*a**4/24+(61-58*t+t*t+600*c-330*EP2)*a**6/720))
    return x-E0,y-N0
def ti(x,y,z=14):
    n=2**z; lon=lambda v:v/n*360-180; lat=lambda v:math.degrees(math.atan(math.sinh(math.pi*(1-2*v/n))))
    return lon(x),lat(y+1),lon(x+1),lat(y)
def clipseg(a,b,box):
    x0,y0,x1,y1=box;dx,dy=b[0]-a[0],b[1]-a[1];t0,t1=0.0,1.0
    for p,q in((-dx,a[0]-x0),(dx,x1-a[0]),(-dy,a[1]-y0),(dy,y1-a[1])):
        if p==0:
            if q<0:return None
        else:
            r=q/p
            if p<0:t0=max(t0,r)
            else:t1=min(t1,r)
            if t0>t1:return None
    if t1-t0<1e-12:return None
    f=lambda t:a if t==0 else b if t==1 else (a[0]+dx*t,a[1]+dy*t)
    return f(t0),f(t1)
ROAD={'motorway':'ROAD_TRUNK','trunk':'ROAD_TRUNK','primary':'ROAD_PRIMARY','secondary':'ROAD_SECONDARY','tertiary':'ROAD_TERTIARY',
      'unclassified':'ROAD_LOCAL','residential':'ROAD_LOCAL','living_street':'ROAD_LOCAL','pedestrian':'ROAD_LOCAL','service':'ROAD_SERVICE'}
def cls(t):
    """線的種類, 依 RudyMap 樣式對標籤的分類. 隧道與不得進入的步道不列入."""
    h=t.get('highway')
    if t.get('tunnel')=='yes' or t.get('area')=='yes': return None
    if h:h=h.replace('_link','')
    if h in ROAD:return ROAD[h]
    if h=='track':return {'grade1':'TRACK_PAVED','grade2':'TRACK_GRAVEL'}.get(t.get('tracktype'),'TRACK')
    if h=='cycleway':return 'CYCLEWAY'
    if h=='steps':return 'STEPS'
    if h in('path','footway','bridleway'):
        if t.get('access')=='acc_no':return None
        if t.get('trail_visibility') in('bad','horrible','no') or t.get('sac_scale') in('demanding_alpine_hiking','difficult_alpine_hiking'):return 'TRAIL_HARD'
        return 'TRAIL'
    if t.get('railway')=='rail':return 'RAILWAY'
    if t.get('waterway')=='river':return 'RIVER'
    if t.get('waterway')=='stream':return 'STREAM'
WATER=('RIVER','STREAM')
OFFNET=('RAILWAY',)+WATER
def main():
    segs=collections.defaultdict(set);pois={};area=[]
    q=lambda p:(round(p[0]*10),round(p[1]*10))
    cache={}
    for l in open('raw.jsonl'):
        o=json.loads(l);t=o['t']
        if o['k']=='n':
            x,y=tm(*o['p'])
            if LO<=x<=HI and LO<=y<=HI: pois[(q((x,y)),t.get('name'),tuple(sorted(t.items())))]=(x,y,t)
            continue
        if t.get('natural') in('sea','nosea','water') or t.get('waterway')=='riverbank':
            area.append((o['tx'],o['ty'],t.get('natural') or 'water',[[tm(*p) for p in r] for r in o['g']]))
        c=cls(t)
        if not c:continue
        nm=t.get('name') or ''
        if nm=='(艱難路線)':nm=''
        ref=t.get('ref') or ''
        route='hknetwork' in t and t['hknetwork'] in('lwn','uwn','rwn','nwn','iwn')
        # 健行路線的編號 (例如路線名稱) 與道路的編號分開: 道路沒有名稱時以編號代替.
        if c.startswith('ROAD') and not nm and not route: nm=ref
        if not route:ref=''
        c=(c,int(route),ref)
        box=ti(o['tx'],o['ty'])
        for r in o['g']:
            for a,b in zip(r,r[1:]):
                s=clipseg((a[1],a[0]),(b[1],b[0]),box)
                if not s:continue
                p,r2=(tm(s[0][1],s[0][0]),tm(s[1][1],s[1][0]))
                s=clipseg(p,r2,(LO,LO,HI,HI))
                if not s:continue
                u,v=q(s[0]),q(s[1])
                if u!=v and (v,u) not in segs[(c,nm)]:segs[(c,nm)].add((u,v))
    # 圖磚接縫: 只有一條線段的端點, 1.5 m 內另有頂點時移到該頂點, 使路網相連.
    net=[k for k in segs if k[0][0] not in OFFNET]
    for _ in range(2):
        deg=collections.Counter()
        for k in net:
            for u,v in segs[k]:deg[u]+=1;deg[v]+=1
        g=collections.defaultdict(list)
        for x in deg:g[(x[0]//15,x[1]//15)].append(x)
        mv={}
        for e in sorted(x for x in deg if deg[x]==1):
            c=[(math.dist(x,e),x) for i in(-1,0,1) for j in(-1,0,1) for x in g[(e[0]//15+i,e[1]//15+j)] if x!=e and x not in mv]
            if c and min(c)[0]<15:mv[e]=min(c)[1]
        f=lambda x:mv.get(x,x)
        for k in net:segs[k]={(f(u),f(v)) for u,v in segs[k] if f(u)!=f(v)}
        print('接縫合併',len(mv))
    lines=[]
    for (c,nm),ss in segs.items():
        adj=collections.defaultdict(list)
        for i,(u,v) in enumerate(ss):adj[u].append((v,i));adj[v].append((u,i))
        used=set()
        def walk(u,v,i):
            path=[u,v];used.add(i)
            while len(adj[v])==2:
                n=[(w,j) for w,j in adj[v] if j not in used]
                if not n:break
                v,j=n[0];used.add(j);path.append(v)
            return path
        for u in list(adj):
            if len(adj[u])!=2:
                for v,i in adj[u]:
                    if i not in used:lines.append((c,nm,walk(u,v,i)))
        for u in list(adj):
            for v,i in adj[u]:
                if i not in used:lines.append((c,nm,walk(u,v,i)))
    pickle.dump((lines,list(pois.values()),area),open('prep.pkl','wb'))
    L=lambda p:sum(math.dist(a,b) for a,b in zip(p,p[1:]))/10
    s=collections.defaultdict(lambda:[0,0,0])
    for c,n,p in lines:s[c[:2]][0]+=1;s[c[:2]][1]+=len(p);s[c[:2]][2]+=round(L(p))
    print(dict(s));print(len(pois),len(area))
if __name__=='__main__':main()
