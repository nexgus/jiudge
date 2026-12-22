"""產生空殼的地圖資料檔: map.txt (線, 地點, 聚落, 範例路線, 真實軌跡), dem.bin (高程格網), water.png (海與水域), district.txt (行政區格網)."""
import json,math,struct,sys,collections
from PIL import Image,ImageDraw
from prep import tm,E0,N0,LO,HI
import legs as G
OUT=sys.argv[1];TR=sys.argv[2]
def inv(x,y):
    # 以牛頓法反算經緯度.
    lat,lon=25.08,121.86
    for _ in range(8):
        a,b=tm(lat,lon);d=1e-5;p=tm(lat+d,lon);q=tm(lat,lon+d)
        j=((p[0]-a)/d,(q[0]-a)/d,(p[1]-b)/d,(q[1]-b)/d);D=j[0]*j[3]-j[1]*j[2]
        ex,ey=x-a,y-b;lat+=(ex*j[3]-ey*j[1])/D;lon+=(j[0]*ey-j[2]*ex)/D
    return lat,lon
# 高程: 30 m 格網, 由南而北, 由西而東, 單位 0.1 m; 原始格網以雙三次內插重新取樣.
raw=open('N25E121.hgt','rb').read()
V=lambda i,j:max(0,struct.unpack_from('>h',raw,2*(i*3601+j))[0])
def cub(p,t):
    a,b,c,d=p;return b+.5*t*(c-a+t*(2*a-5*b+4*c-d+t*(3*(b-c)+d-a)))
def ele(lat,lon):
    r=(26-lat)*3600;c=(lon-121)*3600;i,j=int(r),int(c)
    return max(0,cub([cub([V(i+a,j+b) for b in(-1,0,1,2)],c-j) for a in(-1,0,1,2)],r-i))
N=401;dem=[]
corner={(a,b):inv(a,b) for a in(LO,HI) for b in(LO,HI)}
for r in range(N):
    y=LO+r*30
    for c in range(N):
        x=LO+c*30
        # 雙線性內插四角的經緯度誤差過大, 以逐點反算為準.
        dem.append(round(ele(*inv(x,y))*10))
open(OUT+'/dem.bin','wb').write(struct.pack('>%dh'%len(dem),*dem))
# 水域: 6 m 像素, 第 0 列為北緣, 像素值為水所佔的比例.
# 以四倍解析度繪製再縮小, 使岸線為漸層.
W=2001;Q=4;im=Image.new('L',(W*Q,W*Q),0);d=ImageDraw.Draw(im);P=lambda p:((p[0]-LO)/6*Q+Q/2,(HI-p[1])/6*Q+Q/2)
for kind,v in(('sea',255),('nosea',0),('water',255)):
    for tx,ty,k,g in G.area:
        if k==kind:
            d.polygon([P(p) for p in g[0]],fill=v)
            if k=='water':
                for h in g[1:]:d.polygon([P(p) for p in h],fill=0)
im.resize((W,W),Image.BOX).save(OUT+'/water.png',optimize=True)
# 行政區: 60 m 格網, 以界線為牆填色.
S=60;M=int((HI-LO)/S)+1;adm=Image.new('L',(M,M),0);da=ImageDraw.Draw(adm)
for l in open('raw.jsonl'):
    if '"admin_level"' not in l:continue
    o=json.loads(l)
    if o['k']=='w' and o['t'].get('admin_level') in('4','7'):
        for g in o['g']:da.line([((x-LO)/S,(y-LO)/S) for x,y in(tm(*p) for p in g)],fill=9,width=1)
seeds=[(1,(0,4300)),(2,(1500,0)),(3,(7000,1500)),(4,(-2900,-2800))]
for v,(x,y) in seeds:
    c=(round((x-LO)/S),round((y-LO)/S))
    if adm.getpixel(c)==0:ImageDraw.floodfill(adm,c,v)
    else:print('種子落在界線或已填',v,adm.getpixel(c))
px=adm.load();cnt=collections.Counter(px[i,j] for i in range(M) for j in range(M));print('行政區格數',cnt)
for _ in range(4):
    for i in range(M):
        for j in range(M):
            if px[i,j]==9:
                n=[px[a,b] for a,b in((i-1,j),(i+1,j),(i,j-1),(i,j+1)) if 0<=a<M and 0<=b<M and px[a,b] in(1,2,3,4,5)]
                if n:px[i,j]=collections.Counter(n).most_common(1)[0][0]
for i in range(M):
    for j in range(M):
        x,y=LO+i*S,LO+j*S
        if px[i,j]==1 and y>6450 and x<-1500:px[i,j]=5
adm.resize((400,400)).point(lambda v:v*25).transpose(Image.FLIP_TOP_BOTTOM).save('adm.png')
open(OUT+'/district.txt','w').write('\n'.join(''.join(str(px[i,j]) for i in range(M)) for j in range(M)))
f=open(OUT+'/map.txt','w',encoding='utf-8')
f.write('''# 地圖資料: OpenStreetMap 貢獻者 (Open Database License 1.0), 取自魯地圖 (RudyMap) 的地圖檔.
# 高程資料 (dem.bin): 內政部數值地形模型, 取自魯地圖提供的高程檔.
# 座標: TWD97 二度分帶減去原點 (E %d, N %d), 單位 0.1 m; 折線的第二點以後為與前一點的差.
'''%(E0,N0))
def poly(p):
    o=['%d,%d'%p[0]]
    for a,b in zip(p,p[1:]):o.append('%d,%d'%(b[0]-a[0],b[1]-a[1]))
    return ' '.join(o)
dm=lambda ps:[(round(x*10),round(y*10)) for x,y in ps]
for c,n,p in sorted(G.lines,key=lambda l:(l[0],l[1],l[2])):
    if G.L([(a/10,b/10) for a,b in p])<3 and c[0] in('ROAD_SERVICE','STREAM'):continue
    f.write('L\t%s\t%d\t%s\t%s\t%s\n'%(c[0],c[1],n,c[2],poly(p)))
for n,c,x,y,e in sorted(set(G.places)):f.write('P\t%s\t%s\t%s\t%d,%d\n'%(c,n,e or '',round(x*10),round(y*10)))
for x,y,t in G.pois:
    if t.get('place') in('hamlet','village','suburb','town') and t.get('name'):f.write('S\t%s\t%s\t%d,%d\n'%(t['place'],t['name'],round(x*10),round(y*10)))
# 溪流的路徑圖.
R=G.route
save=G.adj,G.V
w=collections.defaultdict(list)
for c,n,p in G.lines:
    if c[0] in G.WATER:
        for a,b in zip(p,p[1:]):k=math.dist(a,b);w[a].append((b,k));w[b].append((a,k))
G.adj=w;G.V=list(w);river=G.component(w,(2920,5864),(2900,4154));G.adj,G.V=save
legs={
 'live':[R((2600,2830),(2785,3416)),R((2785,3416),(2536,3942))],
 'overlap':[R((1655,1190),(1410,2800)),R((1410,2800),(1918,2850)),R((1918,2850),(2511,2458))],
 'nanya':[R((5290,5310),(5712,4786)),R((5712,4786),(5459,4360))],
 'jilong':[R((560,4640),(827,5299))],
 'mudan':[R((897,2050),(1207,2440))],
 'jinzibei':[R((-1200,1950),(2,1067)),R((2,1067),(1160,520))],
 'long':[R((1570,1180),(2927,1075),(3712,548),(3610,1590),(3545,2571)),R((3545,2571),(2600,2830)),R((2600,2830),(2785,3416))],
 'nanyaPeak':[R((5290,5310),(5712,4786),(5916,4779))],
 'peaks':[R((1839,4290),(1914,3943)),R((1914,3943),(2536,3942)),R((2536,3942),(2785,3416)),R((2785,3416),(2600,2830)),R((2600,2830),(2511,2458))],
 'road':[R((1700,5400),(1839,4290)),R((1839,4290),(2536,3942))],
 'caoshan':[R((3290,2540),(3545,2571))],
 'goldRidge':[R((4250,4800),(3950,3700))],
 'peak555':[R((3158,4043),(3554,4502))],
 'draft':[R((1918,2850),(2020,2490)),R((2020,2490),(2511,2458))],
 'river':[river],
 'halfDown':[R((2785,3416),(2600,2830))],
}
for k,ls in legs.items():
    for i,l in enumerate(ls):f.write('R\t%s\t%d\t%s\n'%(k,i,poly(dm(l))))
    print(k,[round(G.L(l)) for l in ls],[tuple(round(v) for v in l[0]) for l in ls],tuple(round(v) for v in ls[-1][-1]))
for k,fn in(('main','a.jsonl'),('outAndBack','c.jsonl')):
    q=[o for o in map(json.loads,open(TR+'/'+fn)) if o.get('k')=='pt'];pts=dm(tm(o['lat'],o['lon']) for o in q)
    t0=q[0]['t'];f.write('T\t%s\t%d\t%s\t%s\n'%(k,t0,poly(pts),' '.join(str(round((b['t']-a['t'])/1000)) for a,b in zip(q,q[1:]))))
f.close()
