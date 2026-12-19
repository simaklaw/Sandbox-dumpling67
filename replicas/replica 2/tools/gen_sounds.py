#!/usr/bin/env python3
"""Генератор оригинальных звуков для клона раннера. Только numpy + wave, всё синтезируется с нуля.
Запуск: python3 gen_sounds.py <папка вывода>   -> wav 44.1 кГц, 16 бит, моно.
Параметры (ноты, длины, огибающие) можно править прямо здесь."""
import sys, os, wave, json
import numpy as np

SR = 44100
rng = np.random.default_rng(7)

def t(d): return np.linspace(0, d, int(SR*d), endpoint=False)
def env(n, a=0.005, d=0.1, s=0.0, r=0.1, hold=None):
    """ADSR-подобная огибающая по числу семплов n."""
    e = np.zeros(n); a_n=int(SR*a); d_n=int(SR*d); r_n=int(SR*r)
    a_n=max(a_n,1); r_n=min(r_n,n)
    e[:a_n] = np.linspace(0,1,a_n)
    dn = min(d_n, max(n-a_n,0))
    e[a_n:a_n+dn] = np.linspace(1,s,dn) if dn else 0
    e[a_n+dn:] = s
    rel = np.linspace(1,0,r_n); e[n-r_n:] *= rel
    return e
def sine(f, d, ph=0): return np.sin(2*np.pi*f*t(d)+ph)
def tri(f, d): return 2/np.pi*np.arcsin(np.sin(2*np.pi*f*t(d)))
def square(f, d, duty=0.5): return np.where(((f*t(d))%1.0)<duty,1.0,-1.0)
def sweep(f0, f1, d, kind='sine'):
    x = t(d); ph = 2*np.pi*(f0*x + (f1-f0)*x**2/(2*d))
    return np.sin(ph) if kind=='sine' else np.sign(np.sin(ph))
def noise(d): return rng.uniform(-1,1,int(SR*d))
def lowpass(x, fc):
    a = np.exp(-2*np.pi*fc/SR); y = np.zeros_like(x); p=0.0
    for i,v in enumerate(x): p = (1-a)*v + a*p; y[i]=p
    return y
def highpass(x, fc): return x - lowpass(x, fc)
def mix(*parts, n=None):
    n = n or max(len(p) for p in parts); out = np.zeros(n)
    for p in parts: out[:len(p)] += p[:n]
    return out
def place(base, x, at):
    i=int(SR*at); end=min(len(base), i+len(x)); base[i:end]+=x[:end-i]; return base
def norm(x, peak=0.85):
    m = np.max(np.abs(x)) or 1; x = x/m*peak
    f=int(SR*0.003); x[:f]*=np.linspace(0,1,f); x[-f:]*=np.linspace(1,0,f); return x
def note(f, d, wave='tri', a=0.004, dec=0.12, s=0.0, r=0.05, vib=0):
    w = {'sine':sine,'tri':tri,'sq':lambda f,d: square(f,d,0.35)}[wave](f,d)
    return w*env(len(w), a=a, d=dec, s=s, r=r)
def N(name):  # частота ноты A4=440
    names={'C':0,'C#':1,'D':2,'D#':3,'E':4,'F':5,'F#':6,'G':7,'G#':8,'A':9,'A#':10,'B':11}
    k=name[:-1]; o=int(name[-1]); return 440*2**(((o-4)*12+names[k]-9)/12)

S = {}

# --- сбор монеты: две яркие ноты (кварта/квинта вверх), короткий звон, + три высоты для цепочки ---
def coin(base):
    f1, f2 = base, base*1.5  # квинта вверх
    a = mix(note(f1, 0.09, 'sq', dec=0.05, s=0.3, r=0.03)*0.5, note(f1, 0.09, 'sine', dec=0.06, r=0.04)*0.5)
    b = mix(note(f2, 0.30, 'sq', dec=0.12, s=0.15, r=0.18)*0.35, note(f2, 0.30, 'sine', dec=0.15, r=0.2)*0.65, note(f2*2, 0.2, 'sine', dec=0.06, r=0.1)*0.2)
    x = np.zeros(int(SR*0.42)); place(x, a, 0); place(x, b, 0.07); return norm(x, 0.8)
S['coin_1'] = coin(N('B5')); S['coin_2'] = coin(N('C#6')); S['coin_3'] = coin(N('D#6'))

# --- прыжок ---
x = sweep(280, 720, 0.16)*env(int(SR*0.16), a=0.003, d=0.1, r=0.05)
S['jump'] = norm(x, 0.7)
# --- приземление ---
x = mix(lowpass(noise(0.12),600)*env(int(SR*0.12),a=0.001,d=0.08,r=0.04), sine(90,0.12)*env(int(SR*0.12),a=0.001,d=0.1,r=0.02)*0.8)
S['land'] = norm(x, 0.65)
# --- подкат ---
x = lowpass(noise(0.30), 2500)*env(int(SR*0.3), a=0.01, d=0.25, r=0.1)
x = x * np.linspace(1.0, 0.3, len(x)); S['roll'] = norm(x, 0.55)
# --- смена полосы ---
x = highpass(noise(0.11), 1200)*env(int(SR*0.11), a=0.006, d=0.06, r=0.05)
S['lane_switch'] = norm(x, 0.45)
# --- столкновение ---
n = int(SR*0.7)
x = mix(lowpass(noise(0.7), 1500)*env(n, a=0.001, d=0.4, r=0.3)*0.9, sweep(140, 40, 0.7)*env(n, a=0.001, d=0.5, r=0.2))
S['crash'] = norm(x, 0.9)
# --- споткнулся (небольшая ошибка) ---
x = mix(lowpass(noise(0.25), 900)*env(int(SR*0.25),a=0.001,d=0.15,r=0.1), sweep(200,90,0.25)*env(int(SR*0.25),a=0.001,d=0.2,r=0.05)*0.7)
S['stumble'] = norm(x, 0.7)
# --- поднял бонус: арпеджио вверх ---
x = np.zeros(int(SR*0.55))
for i,nm in enumerate(['C5','E5','G5','C6']): place(x, note(N(nm), 0.2, 'tri', dec=0.1, r=0.1), i*0.07)
S['powerup_pickup'] = norm(x, 0.75)
# --- бонус кончился: две ноты вниз ---
x = np.zeros(int(SR*0.4)); place(x, note(N('G5'),0.15,'tri',r=0.08),0); place(x, note(N('C5'),0.22,'tri',r=0.15),0.1)
S['powerup_end'] = norm(x, 0.6)
# --- магнит: петля 1 с (гудение) ---
x = (sine(220,1.0)+0.6*sine(331,1.0)+0.3*sine(441,1.0))*(0.8+0.2*sine(6,1.0))
x *= env(len(x), a=0.05, d=0.01, s=1.0, r=0.05); S['magnet_loop'] = norm(x, 0.35)
# --- активация доски ---
x = mix(sweep(200,900,0.5)*env(int(SR*0.5),a=0.01,d=0.4,r=0.1)*0.6, highpass(noise(0.5),4000)*env(int(SR*0.5),a=0.05,d=0.3,r=0.15)*0.4)
S['board_activate'] = norm(x, 0.75)
# --- доска сломалась (конец защиты) ---
x = mix(sweep(700,150,0.35)*env(int(SR*0.35),a=0.002,d=0.2,r=0.1), highpass(noise(0.35),3000)*env(int(SR*0.35),a=0.001,d=0.2,r=0.1)*0.4)
S['board_break'] = norm(x, 0.7)
# --- клик в меню / назад / отказ ---
x = mix(note(N('A5'), 0.06, 'sq', a=0.001, dec=0.03, r=0.03)*0.5, note(N('A5'), 0.06, 'sine', a=0.001, dec=0.04, r=0.02)); S['ui_click'] = norm(x, 0.6)
x = note(N('E5'), 0.09, 'tri', a=0.001, dec=0.05, r=0.05); S['ui_back'] = norm(x, 0.55)
x = mix(note(110,0.25,'sq',a=0.002,dec=0.1,s=0.5,r=0.1)*0.4, note(104,0.25,'sq',a=0.002,dec=0.1,s=0.5,r=0.1)*0.4); S['ui_error'] = norm(x, 0.5)
# --- покупка: «кассовый» звон ---
x = np.zeros(int(SR*0.7)); place(x, note(N('E6'),0.5,'sine',dec=0.3,r=0.3),0); place(x, note(N('A6'),0.5,'sine',dec=0.3,r=0.3),0.09); place(x, highpass(noise(0.05),5000)*env(int(SR*0.05),a=0.001,d=0.03,r=0.02)*0.3,0)
S['purchase'] = norm(x, 0.7)
# --- забрать награду: фанфара ---
x = np.zeros(int(SR*1.0)); 
for i,(nm,d) in enumerate([('C5',0.12),('E5',0.12),('G5',0.12),('C6',0.5)]): place(x, mix(note(N(nm),d+0.1,'tri',dec=0.1,s=0.4,r=0.12), 0.4*note(N(nm)*2,d+0.1,'sine',dec=0.1,r=0.1)), i*0.11)
S['reward_claim'] = norm(x, 0.75)
# --- открытие коробки: гул вверх + искры ---
n=int(SR*1.1); x = mix(sweep(80,400,1.1)*env(n,a=0.1,d=0.6,r=0.3)*0.5)
for i,nm in enumerate(['E6','G6','B6','E7','G7']): place(x, note(N(nm),0.25,'sine',dec=0.1,r=0.15)*0.35, 0.7+i*0.06)
S['box_open'] = norm(x, 0.7)
# --- миссия выполнена ---
x = np.zeros(int(SR*0.6)); 
for i,nm in enumerate(['G5','B5','D6']): place(x, note(N(nm),0.3,'tri',dec=0.15,s=0.3,r=0.15), i*0.1)
S['mission_complete'] = norm(x, 0.7)
# --- новый рекорд ---
x = np.zeros(int(SR*0.9)); 
for i,nm in enumerate(['C5','G5','C6','E6','G6']): place(x, mix(note(N(nm),0.3,'sq',dec=0.12,s=0.2,r=0.2)*0.4, note(N(nm),0.3,'sine',dec=0.12,r=0.2)*0.5), i*0.09)
S['new_record'] = norm(x, 0.75)
# --- отсчёт и старт ---
S['count_tick'] = norm(note(N('A4'),0.1,'sine',a=0.002,dec=0.06,r=0.05), 0.6)
S['run_start'] = norm(mix(note(N('A5'),0.35,'sine',a=0.003,dec=0.2,r=0.18), 0.4*note(N('A6'),0.35,'sine',dec=0.15,r=0.15)), 0.7)
# --- шаг (для цикла бега) ---
x = mix(lowpass(noise(0.07),1200)*env(int(SR*0.07),a=0.001,d=0.04,r=0.03), sine(110,0.07)*env(int(SR*0.07),a=0.001,d=0.05,r=0.02)*0.5)
S['footstep'] = norm(x, 0.35)
# --- мимо проезжает поезд ---
n=int(SR*1.4); w = mix(lowpass(noise(1.4), 700), 0.5*sweep(90,60,1.4))
x = w*np.concatenate([np.linspace(0,1,int(n*0.45)), np.linspace(1,0,n-int(n*0.45))]); S['train_pass'] = norm(x, 0.6)
# --- рёв/лай погони (короткий шумовой «рык») ---
x = lowpass(noise(0.3),500)*env(int(SR*0.3),a=0.02,d=0.2,r=0.08)*(0.7+0.3*sine(25,0.3)); S['chase_growl'] = norm(x, 0.45)

# --- музыка: 16 с, 120 уд/мин, Am-F-C-G, бас + арпеджио + хэт; оригинальная последовательность ---
bpm=120; beat=60/bpm; bars=8; total=bars*4*beat
music=np.zeros(int(SR*total)); chords=[('A2',['A4','C5','E5']),('F2',['F4','A4','C5']),('C3',['C4','E4','G4']),('G2',['G3','B3','D4'])]
for bar in range(bars):
    root, tones = chords[bar%4]
    for b in range(4):
        at=(bar*4+b)*beat
        place(music, note(N(root),beat*0.9,'sq',a=0.003,dec=0.18,s=0.25,r=0.06)*0.28, at)
        if b%2==0: place(music, sine(60,0.12)*env(int(SR*0.12),a=0.001,d=0.1,r=0.02)*0.45, at)       # «бочка»
        place(music, highpass(noise(0.04),6000)*env(int(SR*0.04),a=0.001,d=0.025,r=0.01)*0.18, at+beat/2)  # хэт
        for k in range(2):
            tn = tones[(b*2+k)%3]
            place(music, note(N(tn),beat/2*0.95,'tri',a=0.003,dec=0.1,s=0.2,r=0.04)*0.24, at+k*beat/2)
S['music_loop'] = norm(music, 0.7)

os.makedirs(sys.argv[1] if len(sys.argv)>1 else 'wav', exist_ok=True)
out = sys.argv[1] if len(sys.argv)>1 else 'wav'
manifest = {}
for name, x in S.items():
    pcm = (np.clip(x,-1,1)*32767).astype('<i2')
    p = os.path.join(out, name+'.wav')
    with wave.open(p,'wb') as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes())
    manifest[name] = {'file': name+'.wav', 'duration_s': round(len(x)/SR,3)}
json.dump(manifest, open(os.path.join(out,'_manifest.json'),'w'), indent=1)
print(len(S),'sounds ->',out)
