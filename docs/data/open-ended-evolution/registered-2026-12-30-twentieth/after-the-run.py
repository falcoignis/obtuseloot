# Looked at after the run, deciding nothing. First: the plugin against the number of acts it drew from, over the thirteen registered
# runs in worlds with deeds. Much else changed between them (what is counted, the test world before the sixteenth), so this shows no
# cause. "wide" is the error widened by the scatter between runs where that is more than the errors allow. Then: newcomers served in
# the living world on this run's own seeds.
import csv,glob,math,sys
B=sys.argv[1] if len(sys.argv)>1 else '..'
RUNS=[('2026-12-25-sixth',10),('2026-12-26-seventh',19),('2026-12-26-eighth',19),('2026-12-27-ninth',24),('2026-12-28-tenth',31),('2026-12-28-eleventh',33),('2026-12-28-twelfth',36),
      ('2026-12-28-thirteenth',39),('2026-12-29-fourteenth',42),('2026-12-29-fifteenth',45),('2026-12-29-sixteenth',48),('2026-12-30-seventeenth',51),('2026-12-30-twentieth',54)]
def ms(v):
    n=len(v); m=sum(v)/n; return m,math.sqrt(sum((x-m)**2 for x in v)/(n-1)/n)
def rows(pattern,third='3'):
    R={}
    for f in glob.glob(f'{B}/{pattern}'):
        for r in csv.DictReader(open(f)):
            if r['third']==third: R[(r['arm'],int(r['seed']))]=r
    return R
def fit(p):
    s=sum(1/e**2 for x,m,e in p); mx=sum(x/e**2 for x,m,e in p)/s; my=sum(m/e**2 for x,m,e in p)/s
    sxx=sum((x-mx)**2/e**2 for x,m,e in p); b=sum((x-mx)*(m-my)/e**2 for x,m,e in p)/sxx
    chi=sum(((m-my-b*(x-mx))/e)**2 for x,m,e in p); df=len(p)-2; se=1/math.sqrt(sxx)
    return 10*b,10*se,10*se*math.sqrt(max(1,chi/df)),chi,df
def say(p): b,se,wide,chi,df=fit(p); return f'{b:+7.3f} ± {se:.3f} ({b/se:+.1f}), wide ± {wide:.3f} ({b/wide:+.1f}), scatter {chi:.0f} on {df}'
for world in ('living-doing','changing-doing','steady-doing'):
    print(world,'(last third; twelve seeds a run; the arm less random parents, or less the kit, seed by seed; change for ten more acts)')
    for col in ('newcomers','trips_led','kinds_served','health_lost'):
        if world.startswith('steady') and col=='newcomers': continue
        for arm in ('selection','unaided'):
            for base in ('neutral','kit'):
                p=[]
                for run,acts in RUNS:
                    R=rows(f'registered-{run}/{world}-24000*.csv')
                    if any(col not in r for r in R.values()): continue   # the sixth run did not measure health
                    s=sorted({k[1] for k in R if k[0]==arm}&{k[1] for k in R if k[0]==base})
                    p.append((acts,*ms([float(R[(arm,x)][col])-float(R[(base,x)][col]) for x in s])))
                print(f'  {col:12s} {arm:9s} less {base:8s} run by run '+' '.join(f'{m:.2f}' for _,m,_ in p))
                print(f'      all runs                              {say(p)}')
                print(f'      without the sixth                     {say([x for x in p if x[0]>10])}')
                print(f'      without the twentieth                 {say([x for x in p if x[0]<54])}')
                print(f'      without either                        {say([x for x in p if 10<x[0]<54])}')
print('\nNewcomers served in the living world, seeds 2401 to 2412, last third: how many over the twelve seeds')
T='registered-2026-12-30-twentieth'; R=rows(f'{T}/living-doing-24000*.csv'); O=rows(f'{T}/the-pairs/51-acts-living*.csv'); N=rows(f'{T}/the-pairs/54-acts-living*.csv'); Q=range(2401,2413)
n=lambda D,arm,s: float(D[(arm,s)]['newcomers'])
print('  '+', '.join(f'{arm} {sum(n(R,arm,s) for s in Q)*8:.0f}' for arm in ('selection','unaided','frozen','small','tracker','kit','neutral','redrawn'))+f', 51 acts with the aids {sum(n(O,"selection",s) for s in Q)*8:.0f}')
def d(name,v): m,e=ms(v); print(f'  {name:58s} {m:+.3f} ± {e:.3f} ({m/e:+.1f})')
d('54 acts less 51, these twelve',[n(N,'selection',s)-n(O,'selection',s) for s in Q])
d('54 acts less 51, all 36',[n(N,'selection',s)-n(O,'selection',s) for s in range(2401,2437)])
d('51 acts less random parents, these twelve',[n(O,'selection',s)-n(R,'neutral',s) for s in Q])
d('54 acts less the kit, these twelve',[n(R,'selection',s)-n(R,'kit',s) for s in Q])
d('54 acts, these twelve',[n(N,'selection',s) for s in Q]); d('54 acts, the 24 further seeds',[n(N,'selection',s) for s in range(2413,2437)]); d('54 acts, all 36',[n(N,'selection',s) for s in range(2401,2437)])
d('random parents, sixteenth, seventeenth and twentieth run',[float(r['newcomers']) for run in ('2026-12-29-sixteenth','2026-12-30-seventeenth',T[11:]) for (arm,_),r in rows(f'registered-{run}/living-doing-24000*.csv').items() if arm=='neutral'])
six=range(2401,2407); L=rows(f'{T}/living-doing-72000*.csv')
d('ahead of random parents, six seeds, short run',[n(R,'selection',s)-n(R,'neutral',s) for s in six]); d('the same in the long run, whose thirds are three times as long',[n(L,'selection',s)-n(L,'neutral',s) for s in six])
print('\nWants met, 54 acts less 51, 36 seeds')
A={(st,w):rows(f'{T}/the-pairs/{st}-acts-{w}*.csv') for st in ('51','54') for w in ('changing-doing','living-doing','steady-doing')}
w1=lambda w: [float(A[('54',w)][('selection',s)]['wants_met'])-float(A[('51',w)][('selection',s)]['wants_met']) for s in range(2401,2437)]
W=('changing-doing','living-doing','steady-doing'); d('the three worlds of a seed averaged',[sum(x)/3 for x in zip(*map(w1,W))])
for w in W: d(w,w1(w))
