# What is read from the twenty-first registered run, as fixed in writing before it.
import csv,glob,math,sys
D=sys.argv[1] if len(sys.argv)>1 else '.'
W=['changing-doing','living-doing','steady-doing']; SEEDS=range(2501,2573); R={}
for state in ('17','54'):
    for f in glob.glob(f'{D}/{state}-acts-*.csv'):
        for r in csv.DictReader(open(f)): R[(state,r['arm'],r['world'],int(r['seed']),int(r['third']))]=r
need=[(st,'selection',w,s,3) for st in ('17','54') for w in W for s in SEEDS]+[('54','neutral','living-doing',s,3) for s in SEEDS]
missing=[k for k in need if k not in R]
print('rows of the last third that are needed:',len(need)-len(missing),'of',len(need),'; missing:',missing or 'none')
def ms(v):
    n=len(v); m=sum(v)/n; return m,math.sqrt(sum((x-m)**2 for x in v)/(n-1)/n)
def value(st,arm,w,s,col,third=3): return float(R[(st,arm,w,s,third)][col])
def say(m,e): return f'{m:+8.3f} ± {e:.3f} ({m/e if e else 0:+.1f} errors)'
def mean(v): v=list(v); return sum(v)/len(v)
NAMED=[('health_lost',W),('trips_led',W),('wants_met',W),('newcomers',W[:2])]
def step(col,worlds,third=3): return ms([mean(value('54','selection',w,s,col,third)-value('17','selection',w,s,col,third) for w in worlds) for s in SEEDS])
def levels(col,worlds): return ', '.join(f'{mean(value(st,"selection",w,s,col) for w in worlds for s in SEEDS):.2f}' for st in ('17','54'))
def second(name,col,worlds,line):
    m,e=step(col,worlds); word='not shown' if abs(m)<=line*e else 'SHOWN, for the '+('worse' if (m>0)==(col=='health_lost') else 'better')
    print(f'  {name:15s} {col:12s} {say(m,e)} {word} ({line} errors asked, {line*e:.3f}; with 17 and 54 acts {levels(col,worlds)}; for each ten of the 37 {m/3.7:+.3f} ± {e/3.7:.3f})')
print('\nSECOND QUESTION: 54 acts less 17, 72 seeds, the plugin with its aids, last third\n over all worlds, the worlds of a seed averaged first')
for col,worlds in NAMED: second('all worlds',col,worlds,2.5)
print(' in one world by itself')
for w in W:
    for col,worlds in NAMED:
        if w in worlds: second(w,col,[w],3)
print('\nPRINTED AND DECIDING NOTHING')
for third in (1,2):
    for col,worlds in NAMED: print(f'  third {third}         {col:12s} {say(*step(col,worlds,third))}')
for col in ('deaths','kinds_served','items_with_proven_deed','ways_of_doing_in_100','abilities_in_100','working_parts','new_shapes'): print(f'  all worlds      {col:24s} {say(*step(col,W))}   (17 and 54 acts: {levels(col,W)})')
print('\nFIRST QUESTION: newcomers served, living world, the plugin with 54 acts less random parents, last third')
m,e=ms([value('54','selection','living-doing',s,'newcomers')-value('54','neutral','living-doing',s,'newcomers') for s in SEEDS])
print(f'  {say(m,e)} {"SHOWN" if m>2*e else "not shown"} (ahead by more than two errors asked, {2*e:.3f}; the plugin {mean(value("54","selection","living-doing",s,"newcomers") for s in SEEDS):.2f}, random parents {mean(value("54","neutral","living-doing",s,"newcomers") for s in SEEDS):.2f})')
