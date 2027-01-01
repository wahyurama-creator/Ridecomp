"""Gambar: medali gir, stempel, sepeda, peta, lentera, ketupat. Semua SVG datar, tanpa clipPath dan gradien."""
from math import cos,sin,pi
from pathlib import Path
IDN=(Path(__file__).parent/'indonesia.txt').read_text()
OUT="Outfit, 'Trebuchet MS', sans-serif"
def teeth(n=30,ro=48.5,ri=44.5,c=50):
    p=[];s=2*pi/n
    for i in range(n):
        a=i*s
        for d,r in ((-.34,ri),(-.16,ro),(.16,ro),(.34,ri)): p.append(f'{c+r*sin(a+d*s):.1f} {c-r*cos(a+d*s):.1f}')
    return 'M'+'L'.join(p)+'Z'
TEETH=teeth()
BOLTS=''.join(f'M{50+38*sin(a):.1f} {50-38*cos(a)-1.9:.1f}a1.9 1.9 0 1 1 0 3.8a1.9 1.9 0 1 1 0-3.8z' for a in [2*pi*i/5 for i in range(5)])
P={'perunggu':dict(edge='#7c4020',ring='#a9592c',face='#cf8048',hi='#eeb488',ink='#351707'),
'perak':dict(edge='#66717c',ring='#8d99a5',face='#b9c4ce',hi='#eaf0f5',ink='#1c242c'),
'emas':dict(edge='#9a6800',ring='#cf9407',face='#f4bd1c',hi='#ffe38a',ink='#3a2600'),
'kunci':dict(edge='#3d3d3d',ring='#262626',face='#1a1a1a',hi='#3a3a3a',ink='#808080'),
'kunci_t':dict(edge='#cfcfcf',ring='#dedede',face='#e9e9e9',hi='#f6f6f6',ink='#767676'),
'subuh':dict(edge='#8a2f3c',ring='#c24a3f',face='#f2894a',hi='#ffd58a',ink='#40131f'),
'malam':dict(edge='#1b2858',ring='#2c3f86',face='#1b2760',hi='#f6e3a1',ink='#0c1233'),
'tahun':dict(edge='#0c5a6b',ring='#148396',face='#1fa6b8',hi='#b8f1f2',ink='#04262e'),
'sepeda':dict(edge='#8f3a08',ring='#c9530f',face='#fc6a1e',hi='#ffb384',ink='#2b0f00'),
'rahasia':dict(edge='#4b2a7d',ring='#6c3fb0',face='#8b5ad6',hi='#d9c2ff',ink='#1f0d3d'),
'ramadan':dict(edge='#b98312',ring='#e0a92e',face='#14365c',hi='#ffe08a',ink='#0a1d36'),
'lebaran':dict(edge='#b98312',ring='#e0a92e',face='#0f5a44',hi='#f3e7b4',ink='#08382a')}
def txt(t,y,s,c,w=800,x=50,ls=0): return f'<text x="{x}" y="{y}" text-anchor="middle" font-family="{OUT}" font-weight="{w}" font-size="{s}" letter-spacing="{ls}" fill="{c}">{t}</text>'
def pa(d,c,extra=''): return f'<path d="{d}" fill="{c}"{extra}></path>'
def ln(d,c,w=2): return f'<path d="{d}" fill="none" stroke="{c}" stroke-width="{w}" stroke-linecap="round" stroke-linejoin="round"></path>'
def ci(x,y,r,c): return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{c}"></circle>'
def bike(x,y,k,c,w=2.4,rider=False):
    b=ln('M3 20a8 8 0 1 0 16 0a8 8 0 1 0-16 0zM31 20a8 8 0 1 0 16 0a8 8 0 1 0-16 0z',c,w)+ln('M11 20L18 7H34L39 20M18 7L24 20H11M24 20L34 7M15.500 3.500H21M17 3.500L18 7M34 7L33 2H37.500',c,w)
    if rider: b+=ln('M19 2L29-9L36-2L36 2M19 2L27 10L24 19M29-9',c,w*1.9)+ci(33,-15,4.2,c)
    return f'<g transform="translate({x} {y}) scale({k})">{b}</g>'
def num(n,unit,s=None):
    s=s or {1:34,2:30,3:25,4:20}[len(n)]
    return lambda p: txt(n,50+s*.42,s*1.22,p['ink']) if p['kecil'] else txt(n,54+s*.18,s,p['ink'])+txt(unit,69,8.5,p['ink'],700,ls=.8)
def monas(p): return pa('M33 74H67L64 69H36Z',p['ink'])+pa('M37 69Q40 61 47.500 60H52.500Q60 61 63 69Z',p['ink'])+pa('M47.600 60L48.800 36H51.200L52.400 60Z',p['ink'])+pa('M44.500 33.500H55.500L53 37H47Z',p['ink'])+pa('M50 22c4 4 4.500 8 0 11.500c-4.500-3.500-4-7.500 0-11.500z',p['hi'])
def bromo(p): return ci(50,38,6,p['hi'])+ci(57,32,5,p['hi'])+ci(50,27,4,p['hi'])+pa('M22 71L39 46L45 51L50 48L56 51L61 46L78 71Z',p['ink'])+ln('M36 62L42 54M50 64V55M64 62L58 54',p['ring'],1.8)
def semeru(p): return ci(57,29,4.4,p['hi'])+ci(63,24,3.4,p['hi'])+pa('M23 71L50 32L77 71Z',p['ink'])+pa('M50 32L59.500 45.700L54 43.500L50 50L46 43.500L40.500 45.700Z',p['hi'])+ln('M37 64L43 56M62 64L57 56',p['ring'],1.8)
def jaya(p): return pa('M20 71L33 46L39 54L50 30L60 50L67 42L80 71Z',p['ink'])+pa('M50 30L56 42L51.500 40L48 46L44.500 42Z',p['hi'])+pa('M33 46L36.500 50.700L33 53L29.800 52Z',p['hi'])+pa('M67 42L71 50.500L67 49.500L63.500 46Z',p['hi'])
def everest(p): return ln('M55 30V19',p['ink'],2)+pa('M55 18.500L65 22L55 25.500Z',p.get('merah','#d8381e'))+pa('M18 71L36 46L42 52L55 29L67 48L82 71Z',p['ink'])+pa('M55 29L64 43.300L58 41.500L54 49L50.500 42.500L46.800 43.500Z',p['hi'])+pa('M36 46L40 50L36.500 53L32.500 51Z',p['hi'])
def subuh(p): return pa('M37 58a13 13 0 0 1 26 0z',p['hi'])+ln('M50 38V32M34.500 44L30.500 40M65.500 44L69.500 40M29 57H24M71 57H76',p['hi'],2.6)+pa('M20 60H80A31 31 0 0 1 20 60Z',p['ink'])+pa('M48 60H52L58 79H42Z',p['face'])+ln('M50 64V67M50 71V75',p['ink'],1.8)
def malam(p): return pa('M57 26a15 15 0 1 0 11 22a13 13 0 0 1-11-22z',p['hi'])+ci(33,32,1.700,p['hi'])+ci(71,30,1.500,p['hi'])+ci(28,46,1.300,p['hi'])+pa('M20 60H80A31 31 0 0 1 20 60Z',p['ink'])+pa('M48 60H52L58 79H42Z',p['ring'])+ln('M50 64V67M50 71V75',p['hi'],1.800)
def tahunbaru(p): return txt('1',60,38,p['ink'])+('' if p['kecil'] else txt('JANUARI',71,7.500,p['ink'],700,ls=.6))+ln('M28 34L32 38M25 46H30M72 34L68 38M75 46H70M38 26L40 31M62 26L60 31',p['hi'],2.400)
def setahun(p): return txt('365',60,28,p['ink']) if p['kecil'] else txt('365',58,25,p['ink'])+txt('HARI',69,8.500,p['ink'],700,ls=1)
def sepeda(p): return bike(27,40,.92,p['ink'],3.200) if p['kecil'] else bike(27,33,.92,p['ink'],2.800)+txt('1.000 KM',70,8.500,p['ink'],700)
def misi(n): return lambda p: ln('M50 24V46M50 25H63L59.500 30.500L63 36H50',p['ink'],2.600)+txt(n,68,20 if len(n)<3 else 17,p['ink'])
def bulan(b,k): return lambda p: pa('M31 35a4 4 0 0 1 4-4H65a4 4 0 0 1 4 4V41H31Z',p['ink'])+pa('M31 43H69V63a4 4 0 0 1-4 4H35a4 4 0 0 1-4-4Z',p['hi'])+ln('M40 27V33M60 27V33',p['ink'],2.800)+txt(b,57,12.500,p['ink'])+''.join(ci(42+8*i,62.500,1.900,p['ink'] if i<k else p['ring']) for i in range(3))
def tanya(p): return txt('?',64,40,p['ink'])
def kali3(p): return txt('3×',58,27,p['ink'])+txt('SEHARI',69,7.500,p['ink'],700,ls=.6)
def kembar(p): return txt('22,2',57,21,p['ink'])+txt('KEMBAR',68,7.500,p['ink'],700,ls=.6)
def bulan_lentera(p): return pa('M46 28a20 20 0 1 0 15 32a17 17 0 0 1-15-32z',p['hi'])+lentera(64,20,.5,p.get('merah','#e0a92e'),p.get('merah','#fff2bd'),0)+ci(38,30,1.300,p['hi'])+ci(72,58,1.200,p['hi'])
def lentera(x,y0,k,c,g,tali=60):
    return f'<g transform="translate({x} {y0}) scale({k})">'+ln(f'M0 {-tali}V8',c,1.400)+pa('M-5 8H5L9 14H-9Z',c)+pa('M-11 14H11L14 34L8 46H-8L-14 34Z',c)+pa('M-7.500 18H-1.500V41H-5.500L-9.500 33.500Z',g)+pa('M7.500 18H1.500V41H5.500L9.500 33.500Z',g)+pa('M-6 46H6L3 51H-3Z',c)+ln('M0 51V58',c,1.800)+'</g>'
def ketupat(x,y,k,a='#9fc24a',b='#d9dd7c',c='#f3e7b4',tail=True):
    u=7;g=''
    for i in range(4):
        for j in range(4):
            X=(i-j)*u;Y=(i+j-3)*u
            g+=pa(f'M{X} {Y-u}L{X+u} {Y}L{X} {Y+u}L{X-u} {Y}Z',a if (i+j)%2 else b)
    g+=ln(f'M0 {-4*u}L{4*u} 0L0 {4*u}L{-4*u} 0Z',c,1.600)
    if tail: g=ln(f'M0 {-4*u}C-9 {-5.6*u} -5 {-6.8*u} 0 {-6.8*u}S9 {-5.6*u} 0 {-4*u}',c,1.800)+ln(f'M0 {4*u}C-3 {5*u} -8 {5.4*u} -9 {7*u}M0 {4*u}C3 {5*u} 8 {5.4*u} 9 {7*u}M0 {4*u}V{6.4*u}',a,2.400)+g
    return f'<g transform="translate({x} {y}) scale({k})">{g}</g>'
def kp(p): return ketupat(50,50,.66,*([p['ink'],p['hi'],p['hi']] if 'merah' in p else ['#9fc24a','#dfe08a',p['hi']]))
def medal(size,tier,art,label='',tertutup=False):
    p=dict(P[tier],kecil=size<60)
    if tier.startswith('kunci'): p['merah']=p['ink']
    night=tier in('malam','ramadan','lebaran')
    sheen='' if night else f'<path d="M27.700 72.300A31.500 31.500 0 0 1 72.300 27.700Z" fill="{p["hi"]}" opacity="0.32"></path>'
    role=f'role="img" aria-label="{label}"' if label else 'aria-hidden="true"'
    return f'<svg width="{size}" height="{size}" viewBox="0 0 100 100" {role} style="display: block; flex: 0 0 auto">{pa(TEETH,p["edge"])}{ci(50,50,42.500,p["ring"])}{pa(BOLTS,p["edge"])}{ci(50,50,33.500,p["edge"])}{ci(50,50,31.500,p["face"])}{sheen}{art(p)}</svg>'
def stamp(size,city,km,shape,c,rot=0,dash=False):
    w=f'stroke="{c}" fill="none"'; d=' stroke-dasharray="4 4"' if dash else ''
    S={'bulat':('<circle cx="50" cy="50" r="46" {w} stroke-width="3"{d}></circle>','<circle cx="50" cy="50" r="40.500" {w} stroke-width="1.200"></circle>'),
    'kotak':('<rect x="3" y="17" width="94" height="66" rx="10" {w} stroke-width="3"{d}></rect>','<rect x="8.500" y="22.500" width="83" height="55" rx="6" {w} stroke-width="1.200"></rect>'),
    'oval':('<ellipse cx="50" cy="50" rx="47.500" ry="35" {w} stroke-width="3"{d}></ellipse>','<ellipse cx="50" cy="50" rx="42" ry="29.500" {w} stroke-width="1.200"></ellipse>'),
    'segi':('<path d="M28 7H72L96 50L72 93H28L4 50Z" {w} stroke-width="3" stroke-linejoin="round"{d}></path>','<path d="M31 13H69L89.500 50L69 87H31L10.500 50Z" {w} stroke-width="1.200"></path>')}[shape]
    s=S[0].replace('{w}',w).replace('{d}',d)+('' if dash else S[1].replace('{w}',w))
    two=' ' in city and len(city)>10
    fs=min(15.5,{'bulat':118,'kotak':122,'oval':122,'segi':112}[shape]/max(len(x) for x in (city.split(' ') if two else [city])))
    orn='' if dash else ln('M36 31q3.500-4 7 0t7 0t7 0t7 0',c,1.800)
    if two: orn='' if shape in('oval','kotak') else orn.replace('M36 31','M36 26'); nama=''.join(txt(x,44+i*14,round(min(fs,14),1),c,800) for i,x in enumerate(city.split(' ')))
    else: nama=txt(city,52,round(fs,1),c,800)
    return f'<svg width="{size}" height="{size}" viewBox="0 0 100 100" role="img" aria-label="{"Belum: " if dash else "Stempel "}{city}, km {km}" style="display: block">'+f'<g transform="rotate({rot} 50 50)">{s}{orn}{nama}{txt("KM "+km,71 if two else 68,11,c,600,ls=.4)}</g></svg>'
K=320/46.4
def xy(lon,lat): return (lon-94.8)*K,(6.2-lat)*K
C=[("Sabang",5.89,95.32),("Banda Aceh",5.55,95.32),("Sigli",5.38,95.96),("Lhokseumawe",5.18,97.14),("Langsa",4.47,97.97),("Medan",3.59,98.67),("Pematangsiantar",2.96,99.06),("Bukittinggi",-0.31,100.37),("Pekanbaru",0.51,101.45),("Jambi",-1.61,103.61),("Palembang",-2.98,104.76),("Bandar Lampung",-5.43,105.26),("Jakarta",-6.20,106.82),("Bandung",-6.92,107.61),("Cirebon",-6.73,108.55),("Semarang",-6.97,110.42),("Yogyakarta",-7.80,110.37),("Surabaya",-7.26,112.75),("Banyuwangi",-8.22,114.37),("Denpasar",-8.65,115.22),("Mataram",-8.58,116.12),("Labuan Bajo",-8.50,119.89),("Kupang",-10.17,123.61),("Makassar",-5.15,119.43),("Banjarmasin",-3.32,114.59),("Palangka Raya",-2.21,113.92),("Pontianak",-0.03,109.34),("Balikpapan",-1.27,116.83),("Samarinda",-0.50,117.15),("Palu",-0.90,119.87),("Gorontalo",0.54,123.06),("Manado",1.47,124.84),("Ternate",0.79,127.38),("Ambon",-3.70,128.18),("Sorong",-0.88,131.26),("Manokwari",-0.86,134.06),("Jayapura",-2.53,140.72),("Merauke",-8.49,140.40)]
def peta(w,land,edge,todo,done,ink,bg=None):
    pts=[xy(c[2],c[1]) for c in C]; i=5; f=58/82
    me=(pts[i][0]+(pts[i+1][0]-pts[i][0])*f,pts[i][1]+(pts[i+1][1]-pts[i][1])*f)
    L=lambda q:'M'+'L'.join(f'{x:.1f} {y:.1f}' for x,y in q)
    return f'<svg width="{w}" height="{w*122/320:.0f}" viewBox="0 0 320 122" role="img" aria-label="Peta Indonesia dengan perjalanan dari Sabang ke Merauke" style="display: block"><path d="{IDN}" fill="{land}" stroke="{edge}" stroke-width="0.6" stroke-linejoin="round"></path><path d="{L([me]+pts[i+1:])}" fill="none" stroke="{todo}" stroke-width="1.1" stroke-dasharray="2.500 2.500"></path>'+''.join(ci(round(x,1),round(y,1),1.100,todo) for x,y in pts[i+1:-1])+f'<path d="{L(pts[:i+1]+[me])}" fill="none" stroke="{done}" stroke-width="2.600" stroke-linecap="round" stroke-linejoin="round"></path>{ci(round(pts[0][0],1),round(pts[0][1],1),2.400,ink)}{ci(round(pts[-1][0],1),round(pts[-1][1],1),2.400,todo)}{ci(round(me[0],1),round(me[1],1),5,done)}{ci(round(me[0],1),round(me[1],1),2,ink)}</svg>'
