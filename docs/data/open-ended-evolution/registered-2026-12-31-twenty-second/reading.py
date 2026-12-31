# What is read from the twenty-second registered run, as fixed in writing before it (the rows and the kit are judged by the test's own code).
# python3 reading.py [folder] [first seed] [last seed] [worlds]
import csv,glob,math,sys
A=sys.argv[1:]; D=A[0] if A else '.'
SEEDS=range(int(A[1]),int(A[2])+1) if len(A)>2 else range(2601,2673)
W=A[3].split(',') if len(A)>3 else ['changing-doing','living-doing','steady-doing']
R={}; STATES=[(acts,rules) for acts in ('17','54') for rules in ('without','with')]
for acts,rules in STATES:
    for f in glob.glob(f'{D}/{acts}-acts-{rules}-the-rules-*.csv'):
        for r in csv.DictReader(open(f)):
            k=(acts,rules,r['arm'],r['world'],int(r['seed']),int(r['third']))
            if k in R: sys.exit(f'twice: {k}')
            R[k]=r
need=[(a,u,'selection',w,s,3) for a,u in STATES for w in W for s in SEEDS]+[('54','with','neutral','living-doing',s,3) for s in SEEDS]
missing=[k for k in need if k not in R]
print('rows of the last third that are needed:',len(need)-len(missing),'of',len(need))
if missing:
    print(f'MISSING: {len(missing)}, for example {missing[:3]}')
    if len(A)<3: sys.exit('nothing is read from an unfinished run')
def ms(v):
    n=len(v); m=sum(v)/n; return m,math.sqrt(sum((x-m)**2 for x in v)/(n-1)/n)
def mean(v): v=list(v); return sum(v)/len(v)
def value(acts,rules,s,col,worlds,third=3,arm='selection'): return mean(float(R[(acts,rules,arm,w,s,third)][col]) for w in worlds)
def say(m,e): return f'{m:+8.3f} ± {e:.3f} ({m/e if e else 0:+.1f} errors)'
NEW=[w for w in W if w!='steady-doing']
NAMED=[('health_lost',W),('trips_led',W),('wants_met',W),('newcomers',NEW)]
VARIETY=('ways_of_doing_in_100','new_ways_of_doing','new_shapes')
def cost(rules,s,col,worlds,third=3): return value('54',rules,s,col,worlds,third)-value('17',rules,s,col,worlds,third)
def price(col,worlds,third=3): return ms([cost('with',s,col,worlds,third)-cost('without',s,col,worlds,third) for s in SEEDS])
def gain(acts,col,worlds,third=3): return ms([value(acts,'with',s,col,worlds,third)-value(acts,'without',s,col,worlds,third) for s in SEEDS])
def level(acts,rules,col,worlds,arm='selection'): return mean(value(acts,rules,s,col,worlds,3,arm) for s in SEEDS)
def word(col,m,e,line): return '' if abs(m)<=line*e else 'better' if (m<0)==(col=='health_lost') else 'worse'
def rows(f):
    over,single=set(),set()
    print('  over all worlds, the worlds of a seed averaged first (2.5 errors asked)')
    for col,worlds in NAMED:
        m,e=f(col,worlds); w=word(col,m,e,2.5); over.add(w); print(f'   {"all worlds":15s} {col:12s} {say(m,e)} {"SHOWN, for the "+w if w else "not shown"}')
    print('  in one world by itself (3 errors asked)')
    for one in W:
        for col,worlds in NAMED:
            if one in worlds: m,e=f(col,[one]); w=word(col,m,e,3); single.add(w); print(f'   {one:15s} {col:12s} {say(m,e)} {"SHOWN, for the "+w if w else "not shown"}')
    return over,single
print('\nLEVELS, last third: 17 acts without and with the rules, 54 acts without and with them')
for col,worlds in NAMED+[(c,W) for c in VARIETY+('kinds_served','deaths')]: print(f'  {col:20s} '+', '.join(f'{level(a,u,col,worlds):.2f}' for a,u in STATES))
print('\nSECOND QUESTION: 54 acts, with the rules less without them')
over,single=rows(lambda col,worlds: gain('54',col,worlds))
better,worse='better' in over,'worse' in over|single
print('\nTHIRD QUESTION: variety with 54 acts, with the rules less without them (2.5 errors asked)')
tenth=told=False
for col in VARIETY:
    m,e=gain('54',col,W); share=m/level('54','without',col,W); low=m<-2.5*e; tenth|=low and share<=-.1; told|=low and share>-.1
    print(f'   {col:22s} {say(m,e)} {share:+.1%} {"SHOWN, lower" if low else "SHOWN, higher" if m>2.5*e else "not shown"}')
stay=better and not worse and not tenth
print(f'\n  one of the four better over all worlds: {better}; one worse, over all or in one: {worse}; variety lower by a tenth or more: {tenth}')
print('  SO: the two rules',('STAY'+('; the price in variety is told to the owner' if told else '')) if stay else 'COME OUT, and the first and fifth question have to be asked again of what is kept')
print('\nFOURTH QUESTION: what the 37 acts cost, with the rules less without them')
def mean_loss(rules,s): return 100*mean((1 if col=='health_lost' else -1)*cost(rules,s,col,worlds)/level('17','without',col,worlds) for col,worlds in NAMED)
for rules in ('without','with'): print(f'   the mean of the four losses, {rules:8s}the rules, percent {say(*ms([mean_loss(rules,s) for s in SEEDS]))}')
m,e=ms([mean_loss('with',s)-mean_loss('without',s) for s in SEEDS]); lower=m<-2*e
print(f'   with less without                                  {say(m,e)} {"SHOWN, lower" if lower else "SHOWN, higher" if m>2*e else "not shown"} (2 errors asked)\n  each by itself (better = the acts cost less)')
over,single=rows(price); dearer='worse' in over|single
print('  SO: the condition of the twenty-first run is','MET' if lower and not dearer and stay else 'NOT met')
if 'living-doing' in W and not any(k[2]=='neutral' for k in missing):
    m,e=ms([value('54','with',s,'newcomers',['living-doing'])-value('54','with',s,'newcomers',['living-doing'],3,'neutral') for s in SEEDS])
    print(f'\nFIFTH QUESTION: newcomers served, living world, the plugin less random parents (2 errors asked)\n   {say(m,e)} {"SHOWN" if m>2*e else "not shown"} (the plugin {level("54","with","newcomers",["living-doing"]):.2f}, random parents {level("54","with","newcomers",["living-doing"],"neutral"):.2f})')
else: print('\nFIFTH QUESTION: NOT ANSWERED, rows of random parents are missing')
print('\nPRINTED AND DECIDING NOTHING')
for one in W:
    for col in VARIETY: print(f'  variety, the rules with 54 acts, {one:15s} {col:22s} {say(*gain("54",col,[one]))} {gain("54",col,[one])[0]/level("54","without",col,[one]):+.1%}')
for rules in ('without','with'):
    for col,worlds in NAMED+[('new_shapes',W)]: print(f'  what the 37 cost, {rules:8s} the rules  {col:12s} {say(*ms([cost(rules,s,col,worlds) for s in SEEDS]))}')
for col,worlds in NAMED+[(c,W) for c in VARIETY]: print(f'  the rules with 17 acts                 {col:22s} {say(*gain("17",col,worlds))}')
for col,worlds in NAMED+[(c,W) for c in VARIETY]: print(f'  54 acts with less 17 without           {col:22s} {say(*ms([value("54","with",s,col,worlds)-value("17","without",s,col,worlds) for s in SEEDS]))}')
for third in (1,2):
    for col,worlds in NAMED: print(f'  the rules with 54 acts, third {third}        {col:12s} {say(*gain("54",col,worlds,third))}')
for col in ('deaths','kinds_served','items_with_proven_deed','abilities_that_do','abilities_in_100','working_parts'):
    print(f'  the rules with 54 acts                 {col:24s} {say(*gain("54",col,W))}')
