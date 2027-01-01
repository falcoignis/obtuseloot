# What the look says, last third, 72 seeds; the error is over seeds.   python3 reading.py
import csv,os,statistics as st
here=os.path.dirname(os.path.abspath(__file__)); W=('changing-doing','living-doing','steady-doing'); S=range(9001,9073)
R={(r['draw'],r['acts'],r['world'],int(r['seed'])):r for r in csv.DictReader(open(here+'/rows.csv'))}
def v(x,a,c,s,ws): ws=[w for w in ws if not (c=='newcomers' and w=='steady-doing')]; return st.mean(float(R[x,a,w,s][c]) for w in ws)
def line(name,base,d,unit=''):
    m=st.mean(d); e=st.stdev(d)/len(d)**.5; print(f'  {name:26s}{base:9.2f}  {m:+8.3f} ± {e:.3f} ({m/e if e else 0:+.1f}){unit}'+(f' {100*m/base:+.1f}%' if base and not unit else ''))
FOUR=(('health_lost',1),('trips_led',-1),('wants_met',-1),('newcomers',-1))  # the sign makes a loss positive
ALL=('health_lost','trips_led','wants_met','newcomers','deaths','kinds_served','ways_of_doing_in_100','new_ways_of_doing','new_shapes','abilities_in_100','abilities_that_do','items_with_proven_deed')
def price(x,s,ws,measures):  # percent of what 17 acts reach today that the 37 cost under this draw, the mean of the measures
    return st.mean(100*sign*(v(x,'54',c,s,ws)-v(x,'17',c,s,ws))/st.mean(v('now','17',c,t,ws) for t in S) for c,sign in measures)
for title,ws in [('ALL WORLDS',W)]+[(w.split('-')[0]+' world',(w,)) for w in W]:
    four=[m for m in FOUR if not (ws==('steady-doing',) and m[0]=='newcomers')]
    print(f'\n==== {title}: the price of the 37 acts, percent of what 17 reach today, mean of the {len(four)} measures')
    base=[price('now',s,ws,four) for s in S]; line('now',0,base,' points')
    for x in ('as-is','turned','half'):
        p=[price(x,s,ws,four) for s in S]; line(x,0,p,' points'); line(x+' less now',0,[a-b for a,b in zip(p,base)],' points')
    for x in ('as-is','turned','half'):
        for a in ('54','17'):
            print(f'-- {x} less now, {a} acts')
            for c in ALL:
                if c=='newcomers' and ws==('steady-doing',): continue
                line(c,st.mean(v('now',a,c,s,ws) for s in S),[v(x,a,c,s,ws)-v('now',a,c,s,ws) for s in S])
    for x in ('now','as-is','turned','half'):
        print(f'-- 54 acts less 17, {x}')
        for c in ALL[:4]:
            if c=='newcomers' and ws==('steady-doing',): continue
            line(c,st.mean(v(x,'17',c,s,ws) for s in S),[v(x,'54',c,s,ws)-v(x,'17',c,s,ws) for s in S])
D=list(csv.DictReader(open(here+'/drawn.csv')))
print('\n==== where new parts came from, percent from near by')
for x in ('as-is','turned','half'):
    for a in ('54','17'):
        r=[d for d in D if d['draw']==x and d['acts']==a]; n=sum(int(d['near_by']) for d in r); print(f"  {x} {a}: {100*n/sum(int(d[k]) for d in r for k in ('near_by','otherwise','nothing_near_by')):.0f}")
