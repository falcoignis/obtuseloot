# What is read from the twenty-fourth registered run, as fixed in writing before it (rows 1 to 7 and the kit are judged by the test's own code).   python3 reading.py
import csv,glob,math,os,sys
D=os.path.dirname(os.path.abspath(__file__)); W=['changing-doing','living-doing','steady-doing']; L='living-doing'; SEEDS=list(range(2801,2873))
KINDS=('walk','walk_led','view_unasked','view_on_purpose','hang','resting','left')
R,V={},{}
for state in ('nobody','counts','ignored'):
    for f in glob.glob(f'{D}/states/{state}-*.csv'):
        for r in csv.DictReader(open(f)):
            k=(state,r['arm'],r['world'],int(r['seed']),int(r['third']))
            if k in R: sys.exit(f'twice: {k}')
            R[k]=r
for r in csv.DictReader(open(D+'/views.csv')): V[r['state'],r['arm'],r['world'],int(r['seed'])]=r
need=[(x,a,L,s) for x in ('nobody','counts') for a in ('selection','neutral','redrawn') for s in SEEDS]+[(x,'selection',w,s) for x in ('counts','ignored') for w in W for s in SEEDS if (x,w)!=('counts',L)]
missing=[k for k in need if k+(3,) not in R or k not in V]
print('rows of the last third that are needed:',len(need)-len(missing),'of',len(need))
lost=sorted({k[3] for k in missing})
if lost: print('SEEDS LEFT OUT:',lost)
if len(lost)>2: sys.exit('NOTHING IS SHOWN: the run is unfinished or too much of it failed')
SEEDS=[s for s in SEEDS if s not in lost]
def mean(v): v=list(v); return sum(v)/len(v)
def ms(v): m=mean(v); return m,math.sqrt(sum((x-m)**2 for x in v)/(len(v)-1)/len(v))
def one(col,x,a,w,s,third=3):
    v=V[x,a,w,s]
    if col=='views begun': return 1000*int(v['begun'])/(int(v['players'])*8000)
    if col=='% of time they took': return 100*(int(v['view_unasked'])+int(v['left']))/sum(int(v[k]) for k in KINDS)
    r=R[x,a,w,s,third]
    if col=='come upon alone': return float(r['wants_met'])-float(r['trips_led'])
    if col=='health lost for the time in the game': return float(r['health_lost'])/(1-(int(v['view_unasked'])+int(v['view_on_purpose'])+int(v['left']))/sum(int(v[k]) for k in KINDS))
    return float(r[col])
def say(m,e): return f'{m:+8.3f} ± {e:.3f} ({m/e if e else 0:+.1f} errors)'
def less(col,a,b,worlds,third=3): return ms([mean(one(col,*a,w,s,third)-one(col,*b,w,s,third) for w in worlds) for s in SEEDS])
def level(col,a,worlds): return mean(one(col,*a,w,s) for w in worlds for s in SEEDS)
P=lambda x:(x,'selection')
for n,x,title in ((1,'nobody','nobody crouches out of a view'),(2,'counts','one view in ten is crouched out of, and that counts')):
    print(f'\n{"FIRST" if n==1 else "SECOND"} QUESTION: row 4 in the living world, {title} (each of the four past 2 errors)'); passed=True
    for col in ('trips_led','wants_met'):
        for other in ('neutral','redrawn'):
            m,e=less(col,P(x),(x,other),[L]); passed&=m>2*e; print(f'   {col:10s} the plugin {level(col,P(x),[L]):6.2f}  {other:8s}{level(col,(x,other),[L]):6.2f}  {say(m,e)} {"SHOWN" if m>2*e else "not shown"}')
    print('  SO: it',('HOLDS' if passed else 'DOES NOT HOLD'))
def table(cols,line,single,better):
    for ws in [W]+[[w] for w in W]:
        for col in cols:
            use=[w for w in ws if col!='newcomers' or w!='steady-doing']
            if not use: continue
            m,e=less(col,P('counts'),P('ignored'),use); b=level(col,P('ignored'),use); shown=abs(m)>(line if len(ws)>1 else single)*e
            print(f'   {ws[0] if len(ws)==1 else "all worlds":15s} {col:22s}{b:8.2f} -> {b+m:8.2f} {say(m,e)} {m/b if b else 0:+.1%} '+('not shown' if not shown else 'SHOWN' if not better else 'SHOWN, for the '+('better' if (m<0)==(col in ('health_lost','views begun','% of time they took')) else 'worse')))
print('\nTHIRD QUESTION: what the rule does where one view in ten is crouched out of, counted less ignored (2.5 errors asked over all worlds, 3 in one by itself)')
table(['views begun','wants_met','health_lost','trips_led','newcomers'],2.5,3,True)
print('\nFOURTH QUESTION: variety, the same (2.5 and 3 errors)'); table(['ways_of_doing_in_100','new_ways_of_doing','new_shapes'],2.5,3,True)
print('\nPRINTED AND DECIDING NOTHING'); table(['% of time they took','come upon alone','health lost for the time in the game','deaths','kinds_served','abilities_that_do'],2.5,3,False)
for col in ('newcomers','come upon alone','health_lost','% of time they took'):
    for x in ('nobody','counts'):
        for other in ('neutral','redrawn'): print(f'   living, {x}, {col}: the plugin {level(col,P(x),[L]):.2f}, less {other} {say(*less(col,P(x),(x,other),[L]))}')
kept=SEEDS; SEEDS=[s for s in SEEDS if s<2813]
for w in W:
    for x in ('nobody','counts'):
        for col in ('trips_led','health_lost','wants_met','health lost for the time in the game'):
            d=ms([one(col,x,'selection',w,s)-one(col,'nobody','kit',w,s) for s in SEEDS]); print(f'   against the kit, twelve seeds, {w}, {x}: {col} {say(*d)} of the kit\'s {level(col,("nobody","kit"),[w]):.2f}')
