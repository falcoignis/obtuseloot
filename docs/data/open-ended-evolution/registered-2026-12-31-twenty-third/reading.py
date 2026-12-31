# What is read from the twenty-third registered run, as fixed in writing before it (the rows and the kit are judged by the test's own code).
# python3 reading.py [folder with the rows of the two states] [first seed] [last seed]
import csv,glob,math,sys
A=sys.argv[1:]; D=A[0] if A else '.'
SEEDS=range(int(A[1]),int(A[2])+1) if len(A)>2 else range(2701,2773)
W=['changing-doing','living-doing','steady-doing']; NEW=W[:2]
R={}
for state in ('without','with'):
    for f in glob.glob(f'{D}/{state}-the-rule-*.csv'):
        for r in csv.DictReader(open(f)):
            k=(state,r['arm'],r['world'],int(r['seed']),int(r['third']))
            if k in R: sys.exit(f'twice: {k}')
            R[k]=r
need=[(a,'selection',w,s,3) for a in ('without','with') for w in W for s in SEEDS]+[(a,'neutral','living-doing',s,3) for a in ('without','with') for s in SEEDS]
missing=[k for k in need if k not in R]
print('rows of the last third that are needed:',len(need)-len(missing),'of',len(need))
lost=sorted({k[3] for k in missing}) # a job that ended in an error of the program: its seed is left out everywhere
if lost: print('SEEDS LEFT OUT:',lost)
if len(lost)>2 or any(2700<s<2713 for s in lost): sys.exit('NOTHING IS SHOWN, SO THE RULE COMES OUT and the plugin that is kept is the one without it (or the run is unfinished)')
SEEDS=[s for s in SEEDS if s not in lost]
def mean(v): v=list(v); return sum(v)/len(v)
def ms(v): m=mean(v); return m,math.sqrt(sum((x-m)**2 for x in v)/(len(v)-1)/len(v))
def value(state,s,col,worlds,third=3,arm='selection'): return mean(float(R[(state,arm,w,s,third)][col]) for w in worlds)
def gain(col,worlds,third=3): return ms([value('with',s,col,worlds,third)-value('without',s,col,worlds,third) for s in SEEDS])
def level(state,col,worlds,arm='selection'): return mean(value(state,s,col,worlds,3,arm) for s in SEEDS)
def say(m,e): return f'{m:+8.3f} ± {e:.3f} ({m/e if e else 0:+.1f} errors)'
NAMED=[('health_lost',W),('trips_led',W),('wants_met',W),('newcomers',NEW)]
VARIETY=('ways_of_doing_in_100','new_ways_of_doing','new_shapes')
def word(col,m,e,line): return '' if abs(m)<=line*e else 'better' if (m<0)==(col=='health_lost') else 'worse'
print('\nLEVELS, last third, without the rule and with it')
for col,worlds in NAMED+[(c,W) for c in VARIETY+('kinds_served','deaths')]: print(f'  {col:22s} {level("without",col,worlds):8.2f} {level("with",col,worlds):8.2f}')
print('\nSECOND QUESTION: what the rule does, with it less without it\n  over all worlds, the worlds of a seed averaged first (2.5 errors asked)')
over,single=set(),set()
for col,worlds in NAMED: m,e=gain(col,worlds); w=word(col,m,e,2.5); over.add(w); print(f'   {"all worlds":15s} {col:12s} {say(m,e)} {m/level("without",col,worlds):+.1%} {"SHOWN, for the "+w if w else "not shown"}')
print('  in one world by itself (3 errors asked)')
for one in W:
    for col,worlds in NAMED:
        if one in worlds: m,e=gain(col,[one]); w=word(col,m,e,3); single.add(w); print(f'   {one:15s} {col:12s} {say(m,e)} {m/level("without",col,[one]):+.1%} {"SHOWN, for the "+w if w else "not shown"}')
print('\nTHIRD QUESTION: variety, with it less without it (2.5 errors asked)')
tenth=told=False
for col in VARIETY:
    m,e=gain(col,W); share=m/level('without',col,W); low=m<-2.5*e; tenth|=low and share<=-.1; told|=low and share>-.1
    print(f'   {col:22s} {say(m,e)} {share:+.1%} {"SHOWN, lower" if low else "SHOWN, higher" if m>2.5*e else "not shown"}')
better,worse='better' in over,'worse' in over|single; stay=better and not worse and not tenth; kept='with' if stay else 'without'
print(f'\n  one of the four better over all worlds: {better}; one worse, over all or in one: {worse}; variety lower by a tenth or more: {tenth}')
print('  SO: the rule','STAYS'+('; the price in variety is told to the owner' if told else '') if stay else 'COMES OUT',f'and the plugin that is kept is the one {kept} it')
print('\nFOURTH QUESTION: newcomers served, living world, the plugin less random parents (2 errors asked)')
for state in (kept,'without' if stay else 'with'):
    m,e=ms([value(state,s,'newcomers',['living-doing'])-value(state,s,'newcomers',['living-doing'],3,'neutral') for s in SEEDS])
    print(f'   {state:8s} {say(m,e)} {"SHOWN" if m>2*e else "not shown"} (the plugin {level(state,"newcomers",["living-doing"]):.2f}, random parents {level(state,"newcomers",["living-doing"],"neutral"):.2f}) {"THIS ONE IS KEPT" if state==kept else "printed, deciding nothing"}')
print('\nPRINTED AND DECIDING NOTHING')
for one in W:
    for col in VARIETY: m,e=gain(col,[one]); print(f'  variety, {one:15s} {col:22s} {say(m,e)} {m/level("without",col,[one]):+.1%}')
for third in (1,2):
    for col,worlds in NAMED+[(c,W) for c in VARIETY]: print(f'  third {third} {col:22s} {say(*gain(col,worlds,third))}')
for col in ('deaths','kinds_served','items_with_proven_deed','abilities_that_do','abilities_in_100','working_parts'): print(f'  {col:24s} {say(*gain(col,W))}')
