#!/usr/bin/env python3
"""Генератор СВОИХ звуков (синтез, лицензия: CC0). Запуск: python3 gen_audio.py OUT_DIR
Нужны numpy и ffmpeg (для OGG). Все звуки созданы с нуля, к оригиналу отношения не имеют."""
import sys, os, wave, subprocess
import numpy as np
SR = 22050
out = sys.argv[1] if len(sys.argv) > 1 else 'audio'
os.makedirs(out, exist_ok=True)
rng = np.random.default_rng(7)

def t(d): return np.arange(int(SR*d))/SR
def env(n, a=0.003, d=0.2, s=0.0, r=0.1, sus=0.0):
    e = np.zeros(n); na=int(a*SR); nd=int(d*SR); nr=int(r*SR)
    e[:na] = np.linspace(0,1,max(na,1))
    e[na:na+nd] = np.linspace(1,s,max(nd,1))
    hold = n-na-nd-nr
    if hold>0: e[na+nd:na+nd+hold]=s
    e[-nr:] = np.minimum(e[-nr:] if len(e)>=nr else e, np.linspace(e[max(n-nr-1,0)],0,nr)) if nr<n else e[-nr:]
    return e
def decay(d, k=6): x=t(d); return np.exp(-k*x/d)
def sine(f,d): return np.sin(2*np.pi*f*t(d))
def save(name, x, gain=0.8):
    x = np.asarray(x, dtype=float); m = np.max(np.abs(x)) or 1
    x = x/m*gain
    fade=int(0.004*SR); x[:fade]*=np.linspace(0,1,fade); x[-fade:]*=np.linspace(1,0,fade)
    pcm=(x*32767).astype('<i2')
    wp=os.path.join(out,name+'.wav')
    with wave.open(wp,'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
def noise(d): return rng.uniform(-1,1,int(SR*d))
def lp(x, a=0.2):
    y=np.zeros_like(x); p=0
    for i,v in enumerate(x): p+=a*(v-p); y[i]=p
    return y
def hp(x,a=0.2): return x-lp(x,a)

NOTES={'C':0,'D':2,'E':4,'F':5,'G':7,'A':9,'B':11}
def freq(name):
    n=NOTES[name[0]]; o=int(name[-1]); sharp='#' in name
    return 440*2**((n+sharp-9)/12+(o-4))
C_MAJ=['C5','D5','E5','F5','G5','A5','B5','C6']

# --- инструменты
def xylo(f,d=0.9):
    x=sine(f,d)+0.35*sine(f*3.0,d)*decay(d,10)+0.15*sine(f*5.4,d)*decay(d,14)
    return x*decay(d,5)
def flute(f,d=0.9):
    x=sine(f,d)+0.2*sine(2*f,d)+0.04*noise(d)
    vib=1+0.004*np.sin(2*np.pi*5*t(d)); x=np.sin(2*np.pi*f*np.cumsum(vib)/SR)+0.2*np.sin(4*np.pi*f*np.cumsum(vib)/SR)+0.04*noise(d)
    e=np.minimum(1,t(d)/0.06)*np.minimum(1,(d-t(d))/0.12); return x*e
def piano(f,d=1.2):
    x=sum(a*sine(f*k,d)*decay(d,3+k*2) for k,a in [(1,1),(2,.5),(3,.3),(4,.15),(5,.08)])
    return x*np.minimum(1,t(d)/0.004)
def harp(f,d=1.4):
    x=sum(a*sine(f*k,d)*decay(d,2+k) for k,a in [(1,1),(2,.4),(3,.2)])
    return x*np.minimum(1,t(d)/0.002)
def sax(f,d=0.9):
    tt=t(d); ph=2*np.pi*f*tt
    x=sum(np.sin(k*ph)/k**0.8 for k in range(1,9))
    x=lp(x,0.25); return x*np.minimum(1,tt/0.05)*np.minimum(1,(d-tt)/0.15)
def pipe(f,d=1.0):
    return flute(f,d)*0.9+0.05*noise(d)
def harmonica(f,d=0.8):
    tt=t(d); x=np.sign(np.sin(2*np.pi*f*tt))*0.4+np.sin(2*np.pi*f*1.005*tt)*0.4
    x=lp(x,0.3); return x*np.minimum(1,tt/0.03)*np.minimum(1,(d-tt)/0.1)
def bell(f,d=1.8):
    x=sum(a*sine(f*r,d)*decay(d,k) for r,a,k in [(1,1,3),(2.76,.6,4),(5.4,.4,5),(8.93,.2,7)]); return x
for i,n in enumerate(C_MAJ,1):
    f=freq(n); save(f'xylophone_{i}',xylo(f)); save(f'flute_{i}',flute(f)); save(f'sax_{i}',sax(f/2)); save(f'bell_note_{i}',bell(f))
for i,n in enumerate(['C4','D4','E4','F4','G4','A4','B4','C5','D5','E5','F5','G5','A5'],1): save(f'piano_{i}',piano(freq(n)))
HARP=['C4','D4','E4','F4','G4','A4','B4','C5','D5','E5','F5','G5','A5','B5']
for i,n in enumerate(HARP,1): save(f'harp_{i}',harp(freq(n)))
PIPE=['C5','D5','E5','F5','G5','A5','B5','C6','D6','E6']
for i,n in enumerate(PIPE,1): save(f'panpipe_{i}',pipe(freq(n)))
HARM=['C4','D4','E4','F4','G4','A4','B4','C5','D5','E5','F5','G5']
for i,n in enumerate(HARM,1): save(f'harmonica_{i}',harmonica(freq(n)))
save('triangle',bell(2400,2.5))

# --- барабаны
def kick(): d=.4; f=120*np.exp(-t(d)*12)+40; return np.sin(2*np.pi*np.cumsum(f)/SR)*decay(d,7)
def snare(): d=.3; return (0.6*noise(d)*decay(d,9)+0.5*sine(190,d)*decay(d,12))
def tom(f): d=.5; ff=f*np.exp(-t(d)*3)+f*0.6; return np.sin(2*np.pi*np.cumsum(ff)/SR)*decay(d,6)
def hat(d=.08): return hp(noise(d),0.5)*decay(d,10)
def cymbal(d=1.6,k=3): return hp(noise(d),0.3)*decay(d,k)
save('drum_kick',kick()); save('drum_snare',snare()); save('drum_tom1',tom(220)); save('drum_tom2',tom(170)); save('drum_floor',tom(110))
save('drum_hat_closed',hat()); save('drum_hat_open',hat(0.5)); save('drum_ride',cymbal(2,3)); save('drum_crash',cymbal(1.8,2.2))

# --- UI / эффекты
def pop(f0=900,d=.12): ff=f0*np.exp(-t(d)*18)+200; return np.sin(2*np.pi*np.cumsum(ff)/SR)*decay(d,8)
for i,f in enumerate([700,900,1100,1400],1): save(f'pop_{i}',pop(f))
save('tap',pop(600,.08)); save('click',hp(noise(.02),.5)*decay(.02,6))
save('toggle_on',np.concatenate([hp(noise(.015),.5)*decay(.015,5),np.zeros(int(SR*.03)),sine(1800,.02)*decay(.02,5)]))
save('toggle_off',np.concatenate([hp(noise(.015),.5)*decay(.015,5),np.zeros(int(SR*.03)),sine(1200,.02)*decay(.02,5)]))
for i,f in enumerate([440,554,659],1): save(f'button_tone_{i}',sine(f,.35)*decay(.35,5)+0.3*sine(2*f,.35)*decay(.35,8))
save('lamp_hum',(sine(100,1)+0.4*sine(200,1)+0.2*sine(300,1))*0.5)
save('chime_1',bell(1318,1.5)); save('chime_2',bell(1568,1.5)); save('chime_3',bell(1760,1.5)); save('chime_4',bell(1976,1.5)); save('chime_5',bell(2093,1.5)); save('chime_6',bell(2349,1.5))
save('success',np.concatenate([xylo(freq(n),.28) for n in ['C5','E5','G5','C6']]))
save('bonk',sine(160,.25)*decay(.25,10)+0.3*sine(320,.25)*decay(.25,14))
save('error_soft',np.concatenate([sine(330,.12),sine(262,.2)])*np.concatenate([decay(.12,4),decay(.2,6)]))
x=t(.5); save('whoosh',lp(noise(.5),.08)*np.sin(np.pi*x/.5)**2)
save('zip_loop',hp(noise(.4),.4)*(0.6+0.4*np.sin(2*np.pi*40*t(.4))))
save('bubble_pop',pop(1200,.07)+0.3*hp(noise(.07),.5)*decay(.07,10))
save('water_loop',lp(noise(1.5),.15)*0.7)
save('motor_loop',(np.sign(np.sin(2*np.pi*55*t(1)))*0.5+sine(110,1)*0.3)*(0.8+0.2*np.sin(2*np.pi*12*t(1))))
save('buzz_loop',(sine(180,1)+0.5*sine(360,1))*(0.7+0.3*np.sin(2*np.pi*30*t(1))))
save('spark_loop',hp(noise(.6),.4)*(rng.uniform(0,1,int(SR*.6))>0.7))
save('coin',np.concatenate([sine(988,.08),sine(1319,.3)*decay(.3,5)]))
save('tongue',pop(500,.1)+0.5*lp(hp(noise(.1),.3),.3)*decay(.1,6))
save('splat',lp(noise(.2),.3)*decay(.2,8)+pop(300,.2))
save('explosion',lp(noise(.7),.08)*decay(.7,5)+sine(60,.7)*decay(.7,4))
save('freeze',bell(3000,.5)*0.5+hp(noise(.5),.6)*decay(.5,5)*0.4)
save('chalk_loop',hp(noise(.3),.55)*0.5)
save('erase',lp(noise(.3),.5)*np.sin(np.pi*t(.3)/.3))
save('tick',hp(noise(.01),.6)*decay(.01,3)); save('tock',sine(900,.03)*decay(.03,5))
def ring(d=1.5): return (sine(2500,d)*(0.5+0.5*np.sign(np.sin(2*np.pi*20*t(d)))))*decay(d,2)
save('alarm_ring',ring()); save('timer_done',np.concatenate([sine(1500,.12)*decay(.12,3)]*3))
save('horn_toot',(np.sign(np.sin(2*np.pi*350*t(.4)))*0.4+sine(350,.4)*.4)*np.minimum(1,t(.4)/.02)*decay(.4,2))
save('siren',np.sin(2*np.pi*np.cumsum(700+300*np.sin(2*np.pi*2*t(1.6)))/SR))
save('doorbell',np.concatenate([bell(1046,1.2)[:int(SR*.5)],bell(784,1.2)]))
save('spinner_loop',lp(noise(1),.05)*(0.6+0.4*np.sin(2*np.pi*14*t(1))))
save('bird_1',np.sin(2*np.pi*np.cumsum(3000+1500*np.sin(2*np.pi*14*t(.25)))/SR)*decay(.25,4))
save('bird_2',np.sin(2*np.pi*np.cumsum(2200+900*np.sin(2*np.pi*8*t(.3)))/SR)*decay(.3,3))
save('bird_3',np.concatenate([sine(3200,.07)*decay(.07,5),sine(2600,.07)*decay(.07,5),sine(3400,.1)*decay(.1,5)]))
save('confetti',hp(noise(.5),.4)*decay(.5,3))
save('party_blow',np.sin(2*np.pi*np.cumsum(500+700*np.minimum(1,t(.5)/.5))/SR)*np.minimum(1,t(.5)/.03)*decay(.5,2))
save('balloon_pop',hp(noise(.12),.2)*decay(.12,9))
save('fan_loop',lp(noise(1),.1)*(0.7+0.3*np.sin(2*np.pi*18*t(1))))
save('gear_creak',lp(hp(noise(.6),.3),.3)*(0.5+0.5*np.sin(2*np.pi*9*t(.6))))
save('splash',lp(noise(.5),.2)*decay(.5,4))
save('slurp',pop(500,.2)*0.6+lp(noise(.2),.2)*0.3)
save('thud_1',tom(90)); save('thud_2',tom(80)); save('thud_3',tom(100))
save('rustle',hp(noise(.4),.3)*decay(.4,4)*0.5)
save('magic_up',np.concatenate([bell(freq(n),.5)*0.8 for n in ['C5','E5','G5','C6','E6']]))
save('hub_music_note_1',xylo(freq('E5'),.5)); save('hub_music_note_2',xylo(freq('G5'),.5))
print('ok')

# --- OGG
if '--ogg' in sys.argv:
    for f in sorted(os.listdir(out)):
        if f.endswith('.wav'):
            subprocess.run(['ffmpeg','-y','-loglevel','error','-i',os.path.join(out,f),'-c:a','libvorbis','-q:a','2',os.path.join(out,f[:-4]+'.ogg')],check=True)
