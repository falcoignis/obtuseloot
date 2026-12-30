# Looked at after the run, deciding nothing: the figures in the record that reading.py does not print.
import csv,glob,statistics as st,random
import sys
B=(sys.argv[1] if len(sys.argv)>1 else '..')+'/'
V={}
for a in ('17','54'):
    for f in glob.glob(B+f'registered-2026-12-30-twenty-first/{a}-acts-*.csv'):
        for r in csv.DictReader(open(f)): V[a,r['arm'],r['world'],int(r['seed']),r['third']]=r
W=('changing-doing','living-doing','steady-doing'); R=range(2501,2573)
g=lambda a,w,s,c,t='3',arm='selection': float(V[a,arm,w,s,t][c])
def ms(x): return st.fmean(x),st.stdev(x)/len(x)**.5
def step(c,ws=W,t='3'): return ms([st.fmean(g('54',w,s,c,t)-g('17',w,s,c,t) for w in ws) for s in R])
for c in ('items_with_proven_deed','abilities_that_do','new_ways_of_doing','deaths'):
    print(c,'%.4f ± %.4f'%step(c),[round(st.fmean(g(a,w,s,c) for w in W for s in R),4) for a in ('17','54')])
print('deaths steady %.4f ± %.4f'%step('deaths',W[2:]),[round(st.fmean(g(a,W[2],s,'deaths') for s in R),4) for a in ('17','54')])
print('health last less first %.2f ± %.2f'%ms([st.fmean(g('54',w,s,'health_lost')-g('17',w,s,'health_lost')-g('54',w,s,'health_lost','1')+g('17',w,s,'health_lost','1') for w in W) for s in R]))
for t in '123': print(t,[('%.2f ± %.2f'%step(c,W[:2] if c=='newcomers' else W,t)) for c in ('health_lost','trips_led','wants_met','newcomers')],[round(st.fmean(g(a,w,s,'health_lost',t) for w in W for s in R),1) for a in ('17','54')])
D=[g('54','living-doing',s,'newcomers')-g('54','living-doing',s,'newcomers','3','neutral') for s in R]; rnd=random.Random(3); fail=low=0; N=200000
for _ in range(N):
    x=rnd.sample(D,12); m,e=ms(x) if len(set(x))>1 else (x[0],0); fail+=m<=2*e; low+=m<=0.042
print('row fails',fail/N,'lead as small',low/N); print('newcomers living %.4f ± %.4f'%step('newcomers',W[1:2]))
c=lambda col: step(col,W[:1])
for col,m,e in (('trips_led',.103,.141),('newcomers',.057,.060),('health_lost',1.197,1.570)):
    a,b=c(col); a*=6/37; b*=6/37; print(col,'even price for six in the changing world %.3f ± %.3f; apart %.1f errors'%(a,b,(m-a)/(e*e+b*b)**.5))
