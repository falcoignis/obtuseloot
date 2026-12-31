# What the look says.   python3 reading.py
import csv,glob,os,statistics as st
here=os.path.dirname(os.path.abspath(__file__)); W=('changing-doing','living-doing','steady-doing'); KINDS=('walk','walk_led','view_unasked','view_on_purpose','hang','resting')
T={(r['state'],r['world'],r['arm'],int(r['seed'])):r for r in csv.DictReader(open(here+'/player-turns-last-third.csv'))}
def share(r,k): return 100*int(r[k])/sum(int(r[x]) for x in KINDS)
def ms(v): m=st.mean(v); e=st.stdev(v)/len(v)**.5; return f'{m:+7.2f} ± {e:.2f} ({m/e if e else 0:+.1f})'
print("WHERE THE TURNS GO, last third, percent of all turns, mean of seeds 2701 to 2712 (lowest to highest seed for unasked views)")
for state in ('with','without'):
    for w in W:
        for arm in ('selection','unaided','neutral','redrawn'):
            rs=[T[state,w,arm,s] for s in range(2701,2713)]; v=[share(r,'view_unasked') for r in rs]
            print(f'  {state:8s}{w:15s}{arm:10s}'+'  '.join(f'{k} {st.mean(share(r,k) for r in rs):5.1f}' for k in KINDS)+f'   ({min(v):.1f} to {max(v):.1f})')
print('unasked views, with the rule less without it, points:'); 
for w in W: print('  ',w,ms([share(T['with',w,'selection',s],'view_unasked')-share(T['without',w,'selection',s],'view_unasked') for s in range(2701,2713)]))
def rows(pattern,arm='selection'):
    X={}
    for f in glob.glob(here+pattern):
        for r in csv.DictReader(open(f)):
            if r['third']=='3' and r['arm']==arm: X[r['world'],int(r['seed'])]=r
    return X
R='/../registered-2026-12-31-twenty-third/'
no,yes=rows('/no-views-*.csv'),rows(R+'states/with-the-rule-*.csv')
red=rows(R+'rows/with/*.csv','redrawn')
MEASURES={'come upon alone':lambda r:float(r['wants_met'])-float(r['trips_led'])}|{c:(lambda r,c=c:float(r[c])) for c in ('trips_led','wants_met','newcomers','health_lost','deaths','ways_of_doing_in_100','new_ways_of_doing','new_shapes','abilities_that_do')}
print('\nVIEWS NOBODY ASKED FOR NEVER BEGIN, less the same seeds of the run (2701 to 2736), last third')
for name,of in MEASURES.items():
    for w in W+('all worlds',):
        ws=W if w=='all worlds' else (w,)
        if name=='newcomers' and w in ('steady-doing',): continue
        if name=='newcomers' and w=='all worlds': ws=W[:2]
        base=st.mean(of(yes[x,s]) for x in ws for s in range(2701,2737)); d=[st.mean(of(no[x,s])-of(yes[x,s]) for x in ws) for s in range(2701,2737)]
        print(f'  {name:22s}{w:15s}{base:8.2f} {ms(d)} {100*st.mean(d)/base:+.1f}%')
print('\nCOME UPON ALONE, the plugin less redrawn abilities (seeds 2701 to 2712; redrawn from the run)')
al=MEASURES['come upon alone']
for w in W:
    b=st.mean(al(red[w,s]) for s in range(2701,2713))
    for name,X in (('as it is',yes),('no unasked views',no)): d=[al(X[w,s])-al(red[w,s]) for s in range(2701,2713)]; print(f'  {w:15s}{name:18s}{ms(d)} {100*st.mean(d)/b:+.1f}%')
print('WANTS MET, the plugin less redrawn abilities, the same')
for w in W:
    for name,X in (('as it is',yes),('no unasked views',no)): print(f'  {w:15s}{name:18s}'+ms([float(X[w,s]['wants_met'])-float(red[w,s]['wants_met']) for s in range(2701,2713)]))
print('\nEACH HUNDREDTH OF THE TIME IN UNASKED VIEWS goes with this much come upon alone (percent of the mean), seeds 2701 to 2712, both states, at the same trips led')
for w in W:
    P=[(share(T[state,w,'selection',s],'view_unasked'),X[w,s]) for state,X in (('with',yes),('without',rows(R+'states/without-the-rule-*.csv'))) for s in range(2701,2713)]
    x=[p[0] for p in P]; z=[float(p[1]['trips_led']) for p in P]; y=[al(p[1]) for p in P]; n=len(P)
    c=lambda a,b:sum((i-st.mean(a))*(j-st.mean(b)) for i,j in zip(a,b)); D=c(x,x)*c(z,z)-c(x,z)**2
    b=(c(x,y)*c(z,z)-c(z,y)*c(x,z))/D; g=(c(z,y)*c(x,x)-c(x,y)*c(x,z))/D; res=[j-st.mean(y)-b*(i-st.mean(x))-g*(k-st.mean(z)) for i,k,j in zip(x,z,y)]
    e=(sum(r*r for r in res)/(n-3)*c(z,z)/D)**.5; print(f'  {w:15s}{100*b/st.mean(y):+.2f} ± {100*e/st.mean(y):.2f} percent')
