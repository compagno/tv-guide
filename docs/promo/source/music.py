import math, random, wave, struct, sys
random.seed(7)
SR=44100; DUR=float(sys.argv[1]) if len(sys.argv)>1 else 62.0
N=int(SR*DUR); out=[0.0]*N
BPM=112; beat=60.0/BPM; bar=4*beat
def f(m): return 440.0*2**((m-69)/12)
# Am F C G  (midi notes root, third, fifth)
prog=[(57,[57,60,64]),(53,[53,57,60]),(48,[52,55,60]),(55,[55,59,62])]
def add(buf,start,amp=1.0):
    s=int(start*SR)
    for i,v in enumerate(buf):
        j=s+i
        if j>=N: break
        out[j]+=v*amp
def tone(freq,dur,att,rel,harm=((1,1.0),),detune=0.0):
    n=int(dur*SR); b=[0.0]*n
    for k,(h,a) in enumerate(harm):
        w=2*math.pi*freq*h*(1+detune)/SR
        for i in range(n):
            t=i/SR
            env=min(1.0,t/att)*min(1.0,(dur-t)/rel) if rel>0 else min(1.0,t/att)
            b[i]+=a*math.sin(w*i)*max(env,0.0)
    return b
def pluck(freq,dur=0.3):
    n=int(dur*SR); b=[0.0]*n
    w=2*math.pi*freq/SR
    for i in range(n):
        t=i/SR; e=math.exp(-t*11)
        b[i]=(math.sin(w*i)+0.4*math.sin(2*w*i)+0.15*math.sin(3*w*i))*e
    return b
def kick():
    n=int(0.2*SR); b=[0.0]*n; ph=0.0
    for i in range(n):
        t=i/SR; fr=45+90*math.exp(-t*28); ph+=2*math.pi*fr/SR
        b[i]=math.sin(ph)*math.exp(-t*14)
    return b
def noise(dur,decay):
    n=int(dur*SR)
    return [(random.random()*2-1)*math.exp(-i/SR*decay) for i in range(n)]
KICK=kick(); HAT=noise(0.05,90); CLAP=noise(0.14,32)
bars=int(DUR/bar)+1
cache={}
for bi in range(bars):
    root,chord=prog[bi%4]; t0=bi*bar
    # pad
    for note in chord:
        key=('pad',note)
        if key not in cache: cache[key]=tone(f(note+12),bar+0.6,0.35,0.7,((1,1.0),(2,0.25)),0.003)
        add(cache[key],t0,0.055)
    # bass
    key=('bass',root)
    if key not in cache: cache[key]=tone(f(root-12),beat*1.5,0.01,0.3,((1,1.0),(2,0.3)))
    for off in (0,2.5):
        if bi>=1: add(cache[key],t0+off*beat,0.22)
    # arp from bar 2
    if bi>=2:
        for k in range(8):
            note=chord[[0,1,2,1,2,1,2,1][k]]+24 if k!=7 else chord[0]+36
            key=('arp',note)
            if key not in cache: cache[key]=pluck(f(note))
            add(cache[key],t0+k*beat/2,0.07)
    # drums from bar 2 (kick/hat), clap from bar 4
    if bi>=2:
        for k in range(4):
            add(KICK,t0+k*beat,0.42)
            add(HAT,t0+k*beat+beat/2,0.05)
    if bi>=4:
        for k in (1,3): add(CLAP,t0+k*beat,0.10)
peak=max(abs(v) for v in out) or 1.0
fi=int(2.0*SR); fo=int(3.0*SR)
data=bytearray()
for i,v in enumerate(out):
    g=0.9/peak
    if i<fi: g*=i/fi
    if i>N-fo: g*=max(0.0,(N-i)/fo)
    x=max(-1.0,min(1.0,v*g))
    data+=struct.pack('<h',int(x*32000))
w=wave.open('music.wav','wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR); w.writeframes(bytes(data)); w.close()
print('ok',DUR)
