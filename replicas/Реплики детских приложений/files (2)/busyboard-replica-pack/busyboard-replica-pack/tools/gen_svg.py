#!/usr/bin/env python3
"""Генератор СВОИХ SVG-ассетов (CC0). Запуск: python3 gen_svg.py OUT_DIR
Стиль: плоские формы, нижняя «грань» объёма, блик. Рисунки оригинальные, не повторяют оригинал; это стартовый набор — заменяйте на более красивые."""
import sys, os, math, colorsys
out = sys.argv[1] if len(sys.argv)>1 else 'svg'
P = dict(yellow='#feef4c',orange='#f38844',red='#db5441',pink='#e3768d',purple='#664c7b',blue='#085ca5',teal='#55b7aa',green='#86c634')
NAMES=list(P); BG='#fce5bb'; INK='#21254b'
def dark(h,k=.78):
    r,g,b=[int(h[i:i+2],16)/255 for i in (1,3,5)]; hh,l,s=colorsys.rgb_to_hls(r,g,b); r,g,b=colorsys.hls_to_rgb(hh,max(0,l*k),s); return '#%02x%02x%02x'%(int(r*255),int(g*255),int(b*255))
def light(h,k=1.25):
    r,g,b=[int(h[i:i+2],16)/255 for i in (1,3,5)]; hh,l,s=colorsys.rgb_to_hls(r,g,b); r,g,b=colorsys.hls_to_rgb(hh,min(1,l*k),s); return '#%02x%02x%02x'%(int(r*255),int(g*255),int(b*255))
def w(sub,name,body,vw,vh,defs=''):
    d=os.path.join(out,sub); os.makedirs(d,exist_ok=True)
    open(os.path.join(d,name+'.svg'),'w',encoding='utf-8').write(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {vw} {vh}" width="{vw}" height="{vh}">{("<defs>"+defs+"</defs>") if defs else ""}{body}</svg>')
def vol(x,y,wd,ht,c,r=14,depth=8):
    return (f'<rect x="{x}" y="{y+depth}" width="{wd}" height="{ht}" rx="{r}" fill="{dark(c)}"/>'
            f'<rect x="{x}" y="{y}" width="{wd}" height="{ht}" rx="{r}" fill="{c}"/>'
            f'<ellipse cx="{x+wd*.25}" cy="{y+ht*.2}" rx="{wd*.16}" ry="{ht*.07}" fill="#fff" opacity=".35"/>')
def face(cx,cy,s=1,mood='happy'):
    eyes=''.join(f'<circle cx="{cx+dx*s}" cy="{cy}" r="{5*s}" fill="#fff"/><circle cx="{cx+dx*s+1*s}" cy="{cy+1*s}" r="{2.6*s}" fill="{INK}"/>' for dx in (-8,8))
    mouth={'happy':f'<path d="M{cx-7*s} {cy+9*s} Q{cx} {cy+17*s} {cx+7*s} {cy+9*s}" fill="none" stroke="{INK}" stroke-width="{2.4*s}" stroke-linecap="round"/>',
           'angry':f'<path d="M{cx-7*s} {cy+14*s} Q{cx} {cy+8*s} {cx+7*s} {cy+14*s}" fill="none" stroke="{INK}" stroke-width="{2.4*s}" stroke-linecap="round"/><path d="M{cx-14*s} {cy-9*s} L{cx-3*s} {cy-4*s} M{cx+14*s} {cy-9*s} L{cx+3*s} {cy-4*s}" stroke="{INK}" stroke-width="{2.6*s}" stroke-linecap="round"/>',
           'wow':f'<ellipse cx="{cx}" cy="{cy+12*s}" rx="{4*s}" ry="{5*s}" fill="{INK}"/>',
           'tongue':f'<path d="M{cx-8*s} {cy+8*s} Q{cx} {cy+18*s} {cx+8*s} {cy+8*s}" fill="{INK}"/><ellipse cx="{cx+3*s}" cy="{cy+14*s}" rx="{3.5*s}" ry="{5*s}" fill="#ff6b8a"/>'}[mood]
    cheeks=f'<ellipse cx="{cx-14*s}" cy="{cy+6*s}" rx="{4*s}" ry="{2.6*s}" fill="#ff8aa0" opacity=".5"/><ellipse cx="{cx+14*s}" cy="{cy+6*s}" rx="{4*s}" ry="{2.6*s}" fill="#ff8aa0" opacity=".5"/>'
    return eyes+mouth+cheeks
def ball(c,r=32,extra=''):
    return f'<circle cx="{r+2}" cy="{r+6}" r="{r}" fill="{dark(c)}"/><circle cx="{r+2}" cy="{r+2}" r="{r}" fill="{c}"/><ellipse cx="{r*.7}" cy="{r*.6}" rx="{r*.3}" ry="{r*.16}" fill="#fff" opacity=".4" transform="rotate(-30 {r*.7} {r*.6})"/>'+extra
def star_path(cx,cy,R,r,n=5):
    pts=[]
    for i in range(n*2):
        a=-math.pi/2+i*math.pi/n; rr=R if i%2==0 else r; pts.append(f'{cx+rr*math.cos(a):.1f},{cy+rr*math.sin(a):.1f}')
    return ' '.join(pts)
def ngon(cx,cy,R,n,rot=-90):
    return ' '.join(f'{cx+R*math.cos(math.radians(rot+i*360/n)):.1f},{cy+R*math.sin(math.radians(rot+i*360/n)):.1f}' for i in range(n))

# ---------- UI
w('ui','home',f'<polygon points="60,10 112,56 8,56" fill="#7a4cc2"/><polygon points="60,10 112,56 60,56" fill="#6a3fb0"/><rect x="18" y="54" width="84" height="56" rx="6" fill="#ffd36b"/><rect x="18" y="104" width="84" height="6" rx="3" fill="#d9a93a"/><rect x="48" y="74" width="24" height="36" rx="12" fill="#a85d2a"/><circle cx="66" cy="94" r="2.5" fill="#ffd36b"/><rect x="82" y="26" width="12" height="24" fill="#6a3fb0"/>',120,120)
w('ui','play','<circle cx="70" cy="76" r="62" fill="#4d9a1f"/><circle cx="70" cy="68" r="62" fill="#86c634"/><polygon points="56,40 56,96 104,68" fill="#fff"/><ellipse cx="44" cy="34" rx="16" ry="7" fill="#fff" opacity=".35" transform="rotate(-30 44 34)"/>',140,140)
for nm,flip in (('next',1),('prev',-1)):
    body=f'<g transform="translate({60 if flip==1 else 60} 0) scale({flip} 1) translate({-60 if flip==1 else 0} 0)"><path d="M10 38 H62 V18 L108 50 L62 82 V62 H10 Z" fill="#c9702f" transform="translate(0,6)"/><path d="M10 38 H62 V18 L108 50 L62 82 V62 H10 Z" fill="#f38844"/></g>' if flip==1 else '<g transform="translate(120 0) scale(-1 1)"><path d="M10 38 H62 V18 L108 50 L62 82 V62 H10 Z" fill="#c9702f" transform="translate(0,6)"/><path d="M10 38 H62 V18 L108 50 L62 82 V62 H10 Z" fill="#f38844"/></g>'
    w('ui','arrow_'+nm,body,120,100)
w('ui','trash',f'<rect x="14" y="26" width="52" height="54" rx="8" fill="#6f7d8c"/><rect x="8" y="16" width="64" height="12" rx="6" fill="#8d9aa8"/><rect x="30" y="8" width="20" height="10" rx="4" fill="#8d9aa8"/><path d="M28 36V70M40 36V70M52 36V70" stroke="#c6d0da" stroke-width="4" stroke-linecap="round"/>',80,90)
w('ui','eraser','<g transform="rotate(-25 50 40)"><rect x="12" y="20" width="76" height="40" rx="8" fill="#f2f2f2"/><rect x="12" y="20" width="34" height="40" rx="8" fill="#4aa8ff"/></g>',100,80)
w('ui','magnifier','<circle cx="40" cy="40" r="26" fill="#cfefff" stroke="#c9702f" stroke-width="8"/><path d="M60 60 L88 88" stroke="#c9702f" stroke-width="12" stroke-linecap="round"/>',100,100)
for i,n in enumerate(NAMES): w('ui',f'swatch_{n}',vol(4,4,56,36,P[n],8,5),64,50)
w('ui','swatch_white',vol(4,4,56,36,'#ffffff',8,5),64,50); w('ui','swatch_black',vol(4,4,56,36,'#2b2b2b',8,5),64,50)
w('ui','toggle_off',vol(4,4,56,100,'#f4e4c8',12,8)+'<circle cx="32" cy="34" r="8" fill="none" stroke="#db5441" stroke-width="4"/><path d="M32 66 V86" stroke="#86c634" stroke-width="4" stroke-linecap="round"/>',64,116)
w('ui','toggle_on',vol(4,4,56,100,'#f4e4c8',12,8)+'<path d="M32 22 V42" stroke="#86c634" stroke-width="4" stroke-linecap="round"/><circle cx="32" cy="76" r="8" fill="none" stroke="#db5441" stroke-width="4"/>',64,116)
w('ui','slider_track','<rect x="0" y="6" width="320" height="6" rx="3" fill="#1c1c3a"/>',320,18)
w('ui','slider_knob',vol(2,2,48,30,'#f6a000',8,5),52,40)
for n in ('yellow','blue','green'): w('ui',f'brick_{n}',vol(4,4,110,56,P[n],10,8),118,72)
# ---------- balls
for n in NAMES: w('balls',f'ball_{n}',ball(P[n]),68,74)
w('balls','ball_angry',ball('#db5441',32,face(34,30,.9,'angry')),68,74)
w('balls','ball_tongue',ball('#86c634',32,face(34,30,.9,'tongue')),68,74)
flake=''.join(f'<g transform="rotate({a} 34 36)"><path d="M34 36 V8 M34 18 L26 12 M34 18 L42 12" stroke="#fff" stroke-width="3" stroke-linecap="round" fill="none"/></g>' for a in range(0,360,60))
w('balls','ball_snowflake','<circle cx="34" cy="38" r="32" fill="#dff4ff"/><circle cx="34" cy="36" r="32" fill="#bfe6ff" stroke="#3a86d8" stroke-width="2"/>'+flake.replace('#fff','#3a86d8'),68,74)
w('balls','ball_bomb',ball('#2b2b2b',32,'<path d="M44 10 Q52 0 60 8" stroke="#a0793a" stroke-width="4" fill="none"/><circle cx="60" cy="7" r="4" fill="#ffcf40"/>'),68,74)
# ---------- digits
for d in range(10):
    c=P[NAMES[d%8]]
    w('digits',f'cube_{d}',vol(4,4,84,84,c,16,8)+f'<text x="46" y="68" font-family="Fredoka,Baloo 2,Arial Rounded MT Bold,sans-serif" font-weight="700" font-size="56" text-anchor="middle" fill="{dark(c,.55)}">{d}</text>',92,100)
for d in range(1,10):
    w('digits',f'circle_{d}',f'<circle cx="60" cy="66" r="54" fill="#5a8f1a"/><circle cx="60" cy="60" r="54" fill="#86c634"/><text x="60" y="82" font-family="Fredoka,Arial Rounded MT Bold,sans-serif" font-weight="700" font-size="60" text-anchor="middle" fill="{[ "#feef4c","#664c7b","#db5441"][(d-1)%3]}">{d}</text>',120,126)
    w('digits',f'triangle_{d}',f'<polygon points="60,14 112,108 8,108" fill="#054a85" transform="translate(0,6)"/><polygon points="60,10 112,104 8,104" fill="#085ca5" stroke="#085ca5" stroke-width="10" stroke-linejoin="round"/><text x="60" y="94" font-family="Fredoka,Arial Rounded MT Bold,sans-serif" font-weight="700" font-size="46" text-anchor="middle" fill="{["#feef4c","#db5441","#664c7b"][(d-1)%3]}">{d}</text>',120,124)
# ---------- instruments
for i,n in enumerate(reversed(NAMES)):  # снизу вверх: зелёный длинный ... жёлтый короткий
    wd=300-i*16
    w('instruments',f'xylo_bar_{i+1}',vol(4,4,wd,52,P[n],12,6)+f'<circle cx="26" cy="30" r="6" fill="#ffe9ef"/><circle cx="{wd-18}" cy="30" r="6" fill="#ffe9ef"/>',wd+8,66)
for k,col in (('white','#ffffff'),('black','#1b1b24')): w('instruments',f'piano_key_{k}',vol(2,2,90 if k=='white' else 56,200 if k=='white' else 120,col,8,6),100 if k=='white' else 64,212 if k=='white' else 132)
# ---------- shapes & stars
for n in NAMES:
    w('shapes',f'star_{n}',f'<polygon points="{star_path(50,56,46,20)}" fill="{dark(P[n])}" stroke="{dark(P[n])}" stroke-width="8" stroke-linejoin="round"/><polygon points="{star_path(50,50,46,20)}" fill="{P[n]}" stroke="{P[n]}" stroke-width="8" stroke-linejoin="round"/>',100,112)
shp={'circle':'<circle cx="50" cy="50" r="44" fill="{c}"/>','square':'<rect x="8" y="8" width="84" height="84" rx="14" fill="{c}"/>','triangle':'<polygon points="50,8 94,90 6,90" fill="{c}" stroke="{c}" stroke-width="8" stroke-linejoin="round"/>',
     'oval':'<ellipse cx="50" cy="50" rx="44" ry="30" fill="{c}"/>','pentagon':f'<polygon points="{ngon(50,52,46,5)}" fill="{{c}}" stroke="{{c}}" stroke-width="6" stroke-linejoin="round"/>','hexagon':f'<polygon points="{ngon(50,50,46,6,0)}" fill="{{c}}" stroke="{{c}}" stroke-width="6" stroke-linejoin="round"/>',
     'heart':'<path d="M50 90 C8 58 6 22 30 16 C42 13 50 22 50 30 C50 22 58 13 70 16 C94 22 92 58 50 90Z" fill="{c}"/>'}
for k,v in shp.items():
    for n in ('orange','pink','purple','blue','teal','yellow'):
        c=P[n]; w('shapes',f'{k}_{n}',v.replace('{c}',c),100,100)
# ---------- gears
def gear(teeth,R,r,c,hole):
    pts=[]
    for i in range(teeth*4):
        a=2*math.pi*i/(teeth*4); rr=R if i%4 in (1,2) else r; pts.append(f'{R+4+rr*math.cos(a):.1f},{R+4+rr*math.sin(a):.1f}')
    return f'<polygon points="{" ".join(pts)}" fill="{c}" stroke="{c}" stroke-width="4" stroke-linejoin="round"/><circle cx="{R+4}" cy="{R+4}" r="{hole}" fill="#fce5bb"/><circle cx="{R+4}" cy="{R+4}" r="{hole*.45}" fill="{dark(c)}"/>'
for nm,(t_,R,c) in {'small':(8,40,P['green']),'mid':(10,52,P['blue']),'large':(14,80,'#f6a000')}.items():
    w('mechanics',f'gear_{nm}',gear(t_,R,R*.82,c,R*.28),2*R+8,2*R+8)
w('mechanics','battery',vol(4,4,56,110,'#d9d9d9',10,6)+'<rect x="14" y="50" width="36" height="50" rx="4" fill="#4a3a2a"/><path d="M34 56 L24 78 H32 L28 98 L42 72 H34 Z" fill="#ffb02e"/><rect x="22" y="-4" width="20" height="10" rx="3" fill="#9a9a9a"/>',64,124)
w('mechanics','bulb_off','<rect x="38" y="0" width="4" height="30" fill="#444"/><rect x="24" y="26" width="32" height="22" rx="4" fill="#232a5c"/><path d="M40 52 C8 52 6 112 40 118 C74 112 72 52 40 52Z" fill="#fff6dc" stroke="#e0c890" stroke-width="3"/><path d="M32 100 L36 80 L44 100 L48 80" stroke="#e0a83a" stroke-width="3" fill="none"/>',80,124)
for n in ('yellow','blue','pink','green'):
    c=P[n]; w('mechanics',f'bulb_glow_{n}',f'<radialGradient id="g" cx=".5" cy=".5" r=".5"><stop offset="0" stop-color="{c}" stop-opacity=".85"/><stop offset="1" stop-color="{c}" stop-opacity="0"/></radialGradient><circle cx="120" cy="120" r="120" fill="url(#g)"/>',240,240)
w('mechanics','spark','<radialGradient id="s"><stop offset="0" stop-color="#fff"/><stop offset=".4" stop-color="#7ff3ff"/><stop offset="1" stop-color="#7ff3ff" stop-opacity="0"/></radialGradient><circle cx="40" cy="40" r="38" fill="url(#s)"/><path d="M44 18 L30 44 H40 L34 64 L52 36 H42 Z" fill="#2fa9d8"/>',80,80)
w('mechanics','zipper_tooth',f'<rect x="0" y="0" width="16" height="9" rx="3" fill="#ffd23f"/><rect x="16" y="0" width="6" height="9" fill="#2a5ab8"/>',24,10)
w('mechanics','zipper_pull',f'<path d="M20 0 H60 L50 90 H30 Z" fill="#d9a93a"/><rect x="26" y="84" width="28" height="44" rx="8" fill="#f2c94c"/>',80,130)
# ---------- characters (простые, свои)
w('characters','frog','<ellipse cx="80" cy="130" rx="72" ry="36" fill="#58a01a"/><ellipse cx="80" cy="120" rx="64" ry="38" fill="#86c634"/><ellipse cx="80" cy="130" rx="38" ry="26" fill="#ffe27a"/><circle cx="46" cy="76" r="22" fill="#86c634"/><circle cx="114" cy="76" r="22" fill="#86c634"/><circle cx="46" cy="74" r="14" fill="#fff"/><circle cx="114" cy="74" r="14" fill="#fff"/><circle cx="48" cy="76" r="7" fill="#21254b"/><circle cx="112" cy="76" r="7" fill="#21254b"/><path d="M44 110 Q80 136 116 110" stroke="#21254b" stroke-width="4" fill="none" stroke-linecap="round"/>',160,170)
w('characters','mosquito','<ellipse cx="40" cy="42" rx="22" ry="12" fill="#cfd8e3" opacity=".8" transform="rotate(-25 40 42)"/><ellipse cx="68" cy="38" rx="22" ry="12" fill="#cfd8e3" opacity=".8" transform="rotate(20 68 38)"/><ellipse cx="54" cy="62" rx="22" ry="14" fill="#4a4f5c"/><circle cx="36" cy="60" r="9" fill="#fff"/><circle cx="34" cy="60" r="4" fill="#21254b"/><path d="M28 66 L8 74" stroke="#4a4f5c" stroke-width="3"/>',90,90)
w('characters','mascot_blob_placeholder','<ellipse cx="60" cy="104" rx="40" ry="10" fill="#000" opacity=".12"/><path d="M60 14 C100 14 112 54 104 82 C98 104 22 104 16 82 C8 54 20 14 60 14Z" fill="#55b7aa"/><ellipse cx="44" cy="34" rx="12" ry="6" fill="#fff" opacity=".4"/>'+face(60,58,1.3,'happy'),120,120)
for i,n in enumerate(('orange','yellow','pink','green','blue')):
    c=P[n]; w('characters',f'fish_{i+1}',f'<path d="M96 40 L124 20 L124 60 Z" fill="{dark(c)}"/><ellipse cx="56" cy="40" rx="48" ry="30" fill="{c}"/><ellipse cx="44" cy="26" rx="14" ry="6" fill="#fff" opacity=".35"/><circle cx="30" cy="34" r="7" fill="#fff"/><circle cx="28" cy="34" r="3.5" fill="#21254b"/><path d="M20 52 Q30 60 40 52" stroke="#21254b" stroke-width="2.5" fill="none"/>',128,80)
for i,n in enumerate(('yellow','orange','pink','purple','blue','teal','green','red')):
    pass
w('characters','sun_face',f'<g>{"".join(f"<polygon points=\"60,-4 68,16 52,16\" fill=\"#ffc928\" transform=\"rotate({a} 60 60)\"/>" for a in range(0,360,30))}</g><circle cx="60" cy="60" r="38" fill="#ffd93b"/>'+face(60,56,1.2,'happy'),120,120)
w('characters','cloud','<ellipse cx="70" cy="70" rx="56" ry="28" fill="#dcecf5"/><circle cx="46" cy="52" r="26" fill="#fff"/><circle cx="82" cy="44" r="32" fill="#fff"/><ellipse cx="72" cy="66" rx="56" ry="26" fill="#fff"/>',140,100)
# ---------- party / notes / honeycomb
for i,n in enumerate(('red','blue','yellow','orange','teal')):
    w('party',f'balloon_{i+1}',f'<ellipse cx="40" cy="52" rx="34" ry="44" fill="{P[n]}"/><ellipse cx="28" cy="34" rx="8" ry="14" fill="#fff" opacity=".35"/><path d="M40 96 L34 106 H46 Z" fill="{dark(P[n])}"/><path d="M40 106 Q30 150 40 190" stroke="#888" stroke-width="2" fill="none"/>',80,196)
    w('party',f'blower_{i+1}',f'<rect x="6" y="30" width="36" height="100" rx="8" fill="{P[n]}"/><rect x="2" y="14" width="44" height="22" rx="8" fill="{dark(P[n])}"/><path d="M12 56 H36 M12 76 H36 M12 96 H36" stroke="#fff" stroke-width="4" opacity=".7"/>',48,136)
for i,n in enumerate(('pink','purple','green','orange','yellow','blue')):
    c=light(P[n],1.1); w('notes',f'sticky_{i+1}',f'<rect x="4" y="8" width="150" height="150" rx="6" fill="{dark(c,.85)}"/><rect x="4" y="4" width="150" height="150" rx="6" fill="{c}"/><circle cx="30" cy="20" r="7" fill="#db5441"/>',160,164)
w('nature','hex_empty',f'<polygon points="{ngon(30,30,28,6,0)}" fill="#f6b21b" stroke="#d79000" stroke-width="3"/>',60,60)
w('nature','hex_honey',f'<polygon points="{ngon(30,30,28,6,0)}" fill="#ffd34a" stroke="#d79000" stroke-width="3"/><ellipse cx="22" cy="20" rx="8" ry="4" fill="#fff" opacity=".5"/>',60,60)
w('nature','bee','<ellipse cx="34" cy="26" rx="14" ry="8" fill="#e6f6ff" opacity=".9"/><ellipse cx="54" cy="24" rx="14" ry="8" fill="#e6f6ff" opacity=".9"/><ellipse cx="46" cy="48" rx="26" ry="20" fill="#ffd23f"/><path d="M38 30 V66 M50 30 V66" stroke="#21254b" stroke-width="7"/><circle cx="26" cy="46" r="6" fill="#fff"/><circle cx="25" cy="46" r="3" fill="#21254b"/>',90,80)
w('nature','tree',f'<rect x="76" y="110" width="28" height="90" rx="6" fill="#8b5a2b"/><circle cx="90" cy="70" r="60" fill="#5d9c24"/><circle cx="56" cy="86" r="38" fill="#6fb12e"/><circle cx="126" cy="84" r="36" fill="#6fb12e"/>'+''.join(f'<ellipse cx="{x}" cy="{y}" rx="6" ry="9" fill="#7b4aa8"/>' for x,y in ((70,92),(100,60),(120,100),(58,60))),180,200)
# ---------- backgrounds (процедурные)
w('backgrounds','sky','<linearGradient id="a" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#9be7ff"/><stop offset="1" stop-color="#e9fbff"/></linearGradient><rect width="360" height="780" fill="url(#a)"/>',360,780)
import random; random.seed(3)
w('backgrounds','night','<linearGradient id="a" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#140f2f"/><stop offset="1" stop-color="#2b2354"/></linearGradient><rect width="360" height="780" fill="url(#a)"/>'+''.join(f'<circle cx="{random.randint(0,360)}" cy="{random.randint(0,600)}" r="{random.choice([1,1,1.5,2])}" fill="#fff" opacity="{random.uniform(.4,1):.2f}"/>' for _ in range(90)),360,780)
w('backgrounds','tiles_blue','<rect width="360" height="780" fill="#30b2f5"/>'+''.join(f'<path d="M{x} 0V780" stroke="#e8f7ff" stroke-width="3"/>' for x in range(0,361,72))+''.join(f'<path d="M0 {y}H360" stroke="#e8f7ff" stroke-width="3"/>' for y in range(0,781,72)),360,780)
w('backgrounds','bricks','<rect width="360" height="780" fill="#b8532f"/>'+''.join(f'<rect x="{x+(36 if (y//28)%2 else 0)-36}" y="{y}" width="70" height="26" rx="2" fill="#c96a40"/>' for y in range(0,780,28) for x in range(0,396,72)),360,780)
w('backgrounds','paper_grid','<rect width="360" height="780" fill="#fff6e0"/>'+''.join(f'<path d="M{x} 0V780" stroke="#e4c88e" stroke-width="1"/>' for x in range(0,361,20))+''.join(f'<path d="M0 {y}H360" stroke="#e4c88e" stroke-width="1"/>' for y in range(0,781,20)),360,780)
w('backgrounds','felt_table','<rect width="360" height="780" fill="#8b3d0e"/><rect x="14" y="14" width="332" height="752" rx="10" fill="#408609"/>'+''.join(f'<circle cx="{x}" cy="{y}" r="22" fill="#1a1205"/>' for x,y in ((18,18),(342,18),(18,390),(342,390),(18,762),(342,762))),360,780)
w('backgrounds','pcb_green','<rect width="360" height="780" fill="#c9e2b8"/>'+''.join(f'<path d="M{random.randint(0,360)} {y} h{random.randint(30,90)} v{random.randint(20,50)}" stroke="#b6d3a2" stroke-width="3" fill="none"/>' for y in range(0,780,26)),360,780)
w('backgrounds','magic_pink','<rect width="360" height="780" fill="#ffc8b9"/>',360,780)
w('backgrounds','cream','<rect width="360" height="780" fill="#fce5bb"/>',360,780)
# ---------- hub stickers (плейсхолдеры, 49 шт.)
shapes_cycle=['circle','square','triangle','pentagon','hexagon','heart','oval']
for i in range(2,50):
    c=P[NAMES[i%8]]; s=shapes_cycle[i%7]
    inner=shp[s].replace('{c}',c)
    w('hub_stickers',f'sticker_g{i:02d}',f'<rect x="2" y="2" width="196" height="196" rx="46" fill="#fff" opacity=".6"/><rect x="12" y="12" width="176" height="176" rx="38" fill="{BG}" stroke="#fff" stroke-width="3"/><g transform="translate(50 40) scale(1)">{inner}</g><text x="100" y="178" font-family="Fredoka,Arial,sans-serif" font-weight="700" font-size="24" text-anchor="middle" fill="{INK}" opacity=".6">G{i:02d}</text>',200,200)
cnt=sum(len(f) for _,_,f in os.walk(out)); print('svg files',cnt)
