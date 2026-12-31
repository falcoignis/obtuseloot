# What the look says, last third, 24 seeds; the error is over seeds.   python3 reading.py
import csv,os,statistics as st
here=os.path.dirname(os.path.abspath(__file__)); W=('changing-doing','living-doing','steady-doing'); S=range(9001,9025); KINDS=('walk','walk_led','view_unasked','view_on_purpose','hang','resting','left')
T={(r['state'],r['world'],int(r['seed'])):r for r in csv.DictReader(open(here+'/views-last-third.csv'))}
R={(r['state'],r['world'],int(r['seed'])):r for r in csv.DictReader(open(here+'/rows.csv')) if r['third']=='3'}
def begun(x,w,s): return 1000*int(T[x,w,s]['unasked_views_begun'])/(int(T[x,w,s]['players'])*8000)
M={'views begun':begun,# A turn in which somebody leaves one is a turn the view took.
   '% of time they took':lambda x,w,s:100*(int(T[x,w,s]['view_unasked'])+int(T[x,w,s]['left']))/sum(int(T[x,w,s][i]) for i in KINDS),
   'come upon alone':lambda x,w,s:float(R[x,w,s]['wants_met'])-float(R[x,w,s]['trips_led'])}
for c in ('trips_led','wants_met','newcomers','health_lost','deaths','ways_of_doing_in_100','new_ways_of_doing','new_shapes'): M[c]=lambda x,w,s,c=c:float(R[x,w,s][c])
def compare(title,a,b):
    print(f'\n== {title}')
    for name,of in M.items():
        for ws in [(w,) for w in W]+[W]:
            if name=='newcomers': ws=tuple(w for w in ws if w!='steady-doing')
            if not ws: continue
            m0=st.mean(of(a,w,s) for w in ws for s in S); d=[st.mean(of(b,w,s)-of(a,w,s) for w in ws) for s in S]; m=st.mean(d); e=st.stdev(d)/len(d)**.5
            print(f'{name:22s}{ws[0] if len(ws)==1 else "all worlds":15s}{m0:9.2f} -> {m0+m:9.2f}  {m:+8.2f} ± {e:.2f} ({m/e if e else 0:+.1f}) {100*m/m0 if m0 else 0:+.1f}%')
for share in ('0.1','0.3','1'):
    compare(f'crouching out of {share}: the rule (ignored -> counts)',f'ignored-{share}',f'counts-{share}')
for share in ('0.1','0.3','1'):
    compare(f'with the rule: nobody crouches -> {share} crouched out of','nobody',f'counts-{share}')
