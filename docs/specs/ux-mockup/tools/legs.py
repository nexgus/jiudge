import pickle,json,math,heapq,collections
from prep import tm,OFFNET,WATER
lines,pois,area=pickle.load(open('prep.pkl','rb'))
CAT=[('man_made','summit_board','PEAK'),('natural','volcano','MUD_VOLCANO'),('natural','valley','VALLEY'),('mountain_pass','yes','SADDLE'),('waterway','waterfall','WATERFALL'),('natural','spring','SPRING'),('natural','hot_spring','HOT_SPRING'),('highway','trailhead','TRAILHEAD'),('tourism','attraction','ATTRACTION'),('tourism','viewpoint','VIEWPOINT'),('historic','ruins','RUIN')]
places=[]
for x,y,t in pois:
    if not t.get('name'):continue
    for k,v,c in CAT:
        if t.get(k)==v:places.append((t['name'],c,x,y,t.get('ele')));break
adj=collections.defaultdict(list)
for c,n,p in lines:
    if c[0] in OFFNET+('TRAIL_HARD',):continue
    for a,b in zip(p,p[1:]):
        w=math.dist(a,b);adj[a].append((b,w));adj[b].append((a,w))
V=list(adj)
def near(x,y):return min(V,key=lambda v:(v[0]-x*10)**2+(v[1]-y*10)**2)
def route(*pts):
    out=[]
    for a,b in zip(pts,pts[1:]):
        s,e=near(*a),near(*b);D={s:0};P={};h=[(0,s)]
        while h:
            d,u=heapq.heappop(h)
            if u==e:break
            if d>D[u]:continue
            for v,w in adj[u]:
                if d+w<D.get(v,1e18):D[v]=d+w;P[v]=u;heapq.heappush(h,(d+w,v))
        r=[e]
        while r[-1]!=s:r.append(P[r[-1]])
        r.reverse();out+=r if not out else r[1:]
    return [(x/10,y/10) for x,y in out]
def component(w,a,b):
    # 溪流: 以 a, b 附近的頂點為兩端的路徑.
    global adj,V
    keep=adj,V;adj=w;seen=set();q=[min(w,key=lambda v:math.dist(v,(a[0]*10,a[1]*10)))]
    while q:
        u=q.pop()
        if u in seen:continue
        seen.add(u);q+=[v for v,_ in w[u]]
    V=list(seen);r=route(a,b);adj,V=keep
    return r
def L(p):return sum(math.dist(a,b) for a,b in zip(p,p[1:]))
def seg(p,a,b):
    dx,dy=b[0]-a[0],b[1]-a[1];l=dx*dx+dy*dy;t=0 if l==0 else max(0,min(1,((p[0]-a[0])*dx+(p[1]-a[1])*dy)/l))
    return math.dist(p,(a[0]+t*dx,a[1]+t*dy)),t
def marks(p,r=50):
    acc=[0]
    for a,b in zip(p,p[1:]):acc.append(acc[-1]+math.dist(a,b))
    o=[]
    for n,c,x,y,e in places:
        d,s=min((lambda q:(q[0],acc[i]+q[1]*(acc[i+1]-acc[i])))(seg((x,y),p[i],p[i+1])) for i in range(len(p)-1))
        if d<=r:o.append((round(s/acc[-1],2),n,c,round(d)))
    return sorted(o)
def tr(f):return [tm(o['lat'],o['lon']) for o in map(json.loads,open(f)) if o.get('k')=='pt']
if __name__=='__main__':
    print(collections.Counter(c for _,c,*_ in places))
    for f in 'ac':
        p=tr(f'../track/{f}.jsonl');print(f,round(L(p)),marks(p))
    pl={}
    for n,c,x,y,e in places:pl.setdefault(n,(x,y))
    for n in('燦光寮山','半屏山','無耳茶壺山','基隆山','牡丹山','三貂嶺山','草山','南雅山','南雅山西峰','苦苓嶺','大鬼瀑布','金瓜石山','本山','大牛埔山','南草山','雞母嶺','楊廷理古道'): print(n,pl.get(n) and tuple(round(v) for v in pl[n]))
    print([ (n,round(x),round(y)) for n,c,x,y,e in places if c in('SADDLE','TRAILHEAD','RUIN','SPRING','WATERFALL','VALLEY')])
    print([ (n,c,round(x),round(y)) for n,c,x,y,e in places if 800<x<3600 and 2800<y<5300])
