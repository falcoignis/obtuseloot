# What the look says.   python3 reading.py [first-look]
import csv,os,statistics as st
import sys
here=os.path.join(os.path.dirname(os.path.abspath(__file__)),*sys.argv[1:]); W=('changing-doing','living-doing','steady-doing'); S=range(9001,9025); KINDS=('walk','walk_led','view_unasked','view_on_purpose','hang','resting')
T={(r['state'],r['world'],int(r['seed'])):r for r in csv.DictReader(open(here+'/player-turns-last-third.csv'))}
R={(x,r['world'],int(r['seed'])):r for x in ('before','after') for r in csv.DictReader(open(f'{here}/{x}-24000-turns-seeds-from-9001.csv')) if r['third']=='3'}
share=lambda k:lambda x,w,s:100*int(T[x,w,s][k])/sum(int(T[x,w,s][i]) for i in KINDS)
M={'% of time '+k:share(k) for k in ('view_unasked','walk_led','hang','resting')}
M['come upon alone']=lambda x,w,s:float(R[x,w,s]['wants_met'])-float(R[x,w,s]['trips_led'])
for c in ('trips_led','wants_met','newcomers','health_lost','deaths','ways_of_doing_in_100','new_ways_of_doing','new_shapes','abilities_that_do'): M[c]=lambda x,w,s,c=c:float(R[x,w,s][c])
for name,of in M.items():
    for ws in [(w,) for w in W]+[W]:
        if name=='newcomers': ws=tuple(w for w in ws if w!='steady-doing')
        if not ws: continue
        b=st.mean(of('before',w,s) for w in ws for s in S); d=[st.mean(of('after',w,s)-of('before',w,s) for w in ws) for s in S]; m=st.mean(d); e=st.stdev(d)/len(d)**.5
        print(f'{name:24s}{ws[0] if len(ws)==1 else "all worlds":15s} before {b:8.2f}  after {b+m:8.2f}  {m:+7.2f} ± {e:.2f} ({m/e if e else 0:+.1f}) {100*m/b if b else 0:+.1f}%')
