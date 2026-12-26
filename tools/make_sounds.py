"""Makes the app's sounds from scratch: soft mallets, a slide whistle, a yawn and a snore.

Needs numpy and ffmpeg:  python tools/make_sounds.py <folder for WAV files> app/src/main/res/raw
"""
import numpy as np, wave, sys, os, subprocess
R=44100; out=sys.argv[1]; res=sys.argv[2]
rng=np.random.default_rng(7)
def t(d): return np.arange(int(R*d))/R
def note(n): return 440*2**((n-69)/12)
def mallet(n,d=.5,bright=.5):
    x=t(d); f=note(n)
    y=np.sin(2*np.pi*f*x)*np.exp(-x*7)+bright*.5*np.sin(2*np.pi*f*3.93*x)*np.exp(-x*26)+bright*.18*np.sin(2*np.pi*f*9.5*x)*np.exp(-x*60)
    return y*np.minimum(1,x/.002)
def put(buf,y,at,g=1.):
    i=int(at*R); buf[i:i+len(y)]+=g*y[:max(0,len(buf)-i)]
def room(y,mix=.16):
    z=y.copy()
    for d,g in((.031,.6),(.047,.45),(.071,.32),(.103,.2)):
        k=int(d*R); z[k:]+=mix*g*y[:-k]
    return z
def lowpass(y,fc):
    n=len(y); F=np.fft.rfft(y,2*n); f=np.fft.rfftfreq(2*n,1/R); return np.fft.irfft(F/(1+(f/fc)**4)**.5)[:n]
def band(y,lo,hi):
    n=len(y); F=np.fft.rfft(y,2*n); f=np.fft.rfftfreq(2*n,1/R); F*=np.exp(-.5*((f-(lo+hi)/2)/((hi-lo)/2))**2); return np.fft.irfft(F)[:n]
def voice(f0,formants,amp,breath=.05):
    """A small creature's voice: a buzz through moving formants. All arguments are curves over time."""
    n=len(f0); ph=2*np.pi*np.cumsum(f0)/R; y=np.zeros(n)
    for h in range(1,26):
        f=f0*h; g=np.zeros(n)
        for (c,w,a) in formants: g+=a*np.exp(-.5*((f-c)/w)**2)
        y+=np.sin(h*ph)*(g+.03)/h**.55*(f<9000)
    noise=lowpass(rng.standard_normal(n),2600)
    return (y+breath*noise)*amp
def curve(n,pts):
    xs,ys=zip(*pts); u=np.linspace(0,1,n); i=np.interp(u,xs,ys); k=int(.012*R)
    return np.convolve(np.pad(i,k,mode='edge'),np.ones(2*k+1)/(2*k+1),'valid')
def save(name,y,peak):
    y=y-y.mean(); f=int(.02*R); y[-f:]*=np.linspace(1,0,f); y=y/np.abs(y).max()*peak
    w=wave.open(f'{out}/{name}.wav','wb'); w.setnchannels(1); w.setsampwidth(2); w.setframerate(R); w.writeframes((y*32767).astype('<i2').tobytes()); w.close()
    subprocess.run(['ffmpeg','-y','-v','error','-i',f'{out}/{name}.wav','-map_metadata','-1','-c:a','libvorbis','-q:a','3',f'{res}/{name}.ogg'],check=True)
    rms=20*np.log10(np.sqrt((y**2).mean())); print(f'{name:12s} {len(y)/R:.2f}s peak {peak:.2f} rms {rms:.1f} dB {os.path.getsize(res+"/"+name+".ogg")} bytes')
# a task is checked off: two quick wooden notes upwards
b=np.zeros(int(.55*R)); put(b,mallet(79,.4,.5),0,.8); put(b,mallet(86,.45,.4),.075,1); save('done',room(b),.55)
# a habit: one softer note
b=np.zeros(int(.4*R)); put(b,mallet(74,.38,.3),0,1); put(b,mallet(81,.3,.2),.05,.35); save('tick',room(b),.45)
# everything is done: a tune that starts brisk and then runs out of energy, like its singer
b=np.zeros(int(2.5*R))
for n,at in((72,0),(76,.13),(79,.26),(84,.39)): put(b,mallet(n,.7,.45),at,.8)
for n in(72,79,84,88): put(b,mallet(n,1.2,.3),.62,.5)
x=t(.95); f=curve(len(x),[(0,note(79)),(.25,note(79)),(1,note(67))]); vib=1+.012*np.sin(2*np.pi*5.5*x)
s=np.sin(2*np.pi*np.cumsum(f*vib)/R)+.22*np.sin(4*np.pi*np.cumsum(f*vib)/R); put(b,s*curve(len(x),[(0,0),(.08,1),(.6,.8),(1,0)]),1.28,.3)
save('all_done',room(b,.22),.6)
# a badge: a proud arpeggio with a shimmer on top
b=np.zeros(int(2.1*R))
for i,n in enumerate((67,72,76,79,84)): put(b,mallet(n,.9,.55),i*.1,.75)
for n in(72,76,79,84,91): put(b,mallet(n,1.4,.35),.62,.46)
for i,n in enumerate((96,100,103,108,103,108)): put(b,mallet(n,.35,.1),.72+i*.075,.13)
save('badge',room(b,.25),.62)
# the sloth drops in: a slide whistle going down, and a soft landing
x=t(.62); f=curve(len(x),[(0,1150),(.75,520),(1,560)]); ph=2*np.pi*np.cumsum(f*(1+.01*np.sin(2*np.pi*7*x)))/R
s=(np.sin(ph)+.15*np.sin(2*ph)+.05*band(rng.standard_normal(len(x)),600,1500)/.3)*curve(len(x),[(0,0),(.06,.8),(.8,.7),(1,0)])
b=np.zeros(int(.95*R)); put(b,s,0,.42); put(b,mallet(55,.35,.15),.6,.8); save('drop',room(b),.4)
# poked: a grumpy little "hmm?"
n=int(.5*R); f0=curve(n,[(0,190),(.35,165),(1,262)]); save('hmm',room(voice(f0,[(320,130,1),(1050,220,.35),(2300,300,.1)],curve(n,[(0,0),(.12,1),(.7,.85),(1,0)]),.02),.1),.42)
# a yawn: the mouth opens, holds, and closes with a sigh
n=int(1.55*R); f0=curve(n,[(0,210),(.3,330),(.55,300),(1,135)])*(1+.008*np.sin(2*np.pi*4.5*np.arange(n)/R)); f1=curve(n,[(0,330),(.35,820),(.65,700),(1,340)]); f2=curve(n,[(0,900),(.35,1350),(.7,1150),(1,780)])
save('yawn',room(voice(f0,[(f1,150,1),(f2,200,.45),(2700,350,.12)],curve(n,[(0,0),(.12,.45),(.35,1),(.65,.7),(1,0)]),.09),.14),.4)
# asleep: one snore, in and out
n=int(1.7*R); x=np.arange(n)/R; r=lowpass(rng.standard_normal(n),900); flut=.5+.5*np.sign(np.sin(2*np.pi*np.cumsum(curve(n,[(0,34),(.42,26),(1,26)]))/R)); flut=lowpass(flut,180)
inn=r*flut*curve(n,[(0,0),(.1,.6),(.36,1),(.44,0),(1,0)])*2.2; o=np.sin(2*np.pi*np.cumsum(curve(n,[(0,700),(.55,700),(1,430)]))/R)*curve(n,[(0,0),(.52,0),(.62,.35),(.8,.3),(1,0)])*.35
save('snore',room(inn+o+.1*r*curve(n,[(0,0),(.52,0),(.7,1),(1,0)]),.1),.42)
# a leaf is eaten: a few crisp bites, each a little softer
b=np.zeros(int(2.6*R))
for i in range(6):
    n=int(.13*R); x=np.arange(n)/R; crisp=band(rng.standard_normal(n),1400,5200)*np.exp(-x*38)+.7*band(rng.standard_normal(n),300,1100)*np.exp(-x*30)
    crisp*=1+.8*np.sign(np.sin(2*np.pi*70*x)); put(b,crisp*np.minimum(1,x/.003),.02+i*.37,.9-.1*i)
save('munch',room(b,.1),.55)
# something new for the wardrobe: a little bell and a rustle
b=np.zeros(int(1.1*R)); n=int(.22*R); x=np.arange(n)/R; put(b,band(rng.standard_normal(n),2500,7000)*np.sin(np.pi*x/x[-1])**2,0,.12)
for i,n in enumerate((83,88)): put(b,mallet(n,.8,.6),.16+i*.09,.8)
put(b,mallet(100,.5,.15),.3,.18); save('purchase',room(b,.22),.5)
# a promotion: a fanfare that sits down before the end
b=np.zeros(int(2.4*R))
def horn(n,d):
    x=t(d); f=note(n)*(1+.006*np.sin(2*np.pi*5.5*x)); ph=2*np.pi*np.cumsum(f)/R
    return sum(np.sin(h*ph)/h**1.25 for h in range(1,9))*np.minimum(1,x/.025)*np.minimum(1,(d-x)/.06)
for n,at,d in((67,0,.13),(67,.16,.1),(67,.29,.1),(72,.42,.32),(76,.78,.3)): put(b,horn(n,d),at,.4)
x=t(1.0); f=curve(len(x),[(0,note(79)),(.4,note(79)),(1,note(64))]); ph=2*np.pi*np.cumsum(f*(1+.01*np.sin(2*np.pi*5*x)))/R
put(b,sum(np.sin(h*ph)/h**1.4 for h in range(1,7))*curve(len(x),[(0,0),(.05,1),(.5,.8),(1,0)]),1.12,.42)
save('promotion',room(lowpass(b,3800),.22),.3)
