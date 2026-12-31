# Looked at after the twenty-second run and deciding nothing: how many ways of doing and shapes are at work in the whole world at a time, and what is worn
# at the end. Reads the raw output (the artifacts of run 52907558474, unpacked into one folder), which is not kept here.   python3 after-the-run.py folder
import re,statistics as st,collections,sys
B=sys.argv[1]; W=('changing-doing','living-doing','steady-doing'); S=range(2601,2673)
def path(state,w,s): return B+('/short/54-with' if state=='54-with' and s<=2612 else f'/states/{state}')+f'/{w}-{s}.err'
def read(state,w,s):
    out={}; worn=None
    for l in open(path(state,w,s)):
        m=re.match(rf'ways {w} {s} selection in twelfths.*?: (.*)$',l)
        if m:
            t=[[list(map(int,x.split('/'))) for x in one.split()] for one in m[1].split(', ')][-4:]
            out['ways of doing at work']=st.fmean(a[2] for a,b in t); out['shapes at work']=st.fmean(b[1] for a,b in t)
        if worn is None and l.startswith('  worn at the end'):
            worn=collections.Counter({k:int(v) for k,v in re.findall(r'([a-z_]+)=(\d+)',l.split('verbs {')[1].split('}')[0])}); out['evolved abilities worn']=int(re.search(r'(\d+) evolved',l)[1])
    return out,worn
USE='push toss put swap recall lure ride hold view follow give mimic soar bounce weight beacon hitch'.split()
def ms(v): return st.fmean(v),st.stdev(v)/len(v)**.5
D={(a,w,s):read(a,w,s) for a in ('54-with','54-without') for w in W for s in S}
for d,worn in D.values(): d['acts worn that give somebody something']=sum(v for k,v in worn.items() if k in USE); d['acts worn that give nobody anything']=sum(v for k,v in worn.items() if k not in USE)
print('54 acts, last third (what is worn: at the end), without the two rules, and with less without:')
for m in D['54-with',W[0],2601][0]:
    for ws in (W,)+tuple((x,) for x in W):
        f=lambda a,s: st.fmean(D[a,w,s][0][m] for w in ws); a,e=ms([f('54-with',s)-f('54-without',s) for s in S]); b=st.fmean(f('54-without',s) for s in S)
        print(f'  {m:40s} {ws[0] if len(ws)==1 else "all worlds":15s} {b:8.1f} {a:+8.2f} ± {e:.2f} {a/b:+.1%}')
print('acts worn at the end for each run, without and with:')
for k in sorted({k for d,worn in D.values() for k in worn}):
    p,q=([D[a,w,s][1][k] for w in W for s in S] for a in ('54-without','54-with')); a,e=ms([y-x for x,y in zip(p,q)])
    print(f'  {k:9s} {"gives something" if k in USE else "":16s} {st.fmean(p):7.1f} {st.fmean(q):7.1f} {a:+7.1f} ± {e:.1f}{" *" if abs(a)>2*e else ""}')
