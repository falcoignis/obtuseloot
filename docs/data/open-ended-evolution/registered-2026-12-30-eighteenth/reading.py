# What is read from the eighteenth registered run, as fixed in writing before it: 51 acts less 45, last third, seed by seed,
# the worlds of a seed averaged first; shown past two and a half errors.
import csv,glob,math,sys
D=sys.argv[1] if len(sys.argv)>1 else '.'
W=['changing-doing','living-doing','steady-doing']; SEEDS=range(2101,2137); LINE=2.5
R={}
for state in ('45','48','51'):
    for f in glob.glob(f'{D}/{state}-acts-*.csv'):
        for r in csv.DictReader(open(f)):
            if r['third']=='3' and r['arm']=='selection': R[(state,r['world'],int(r['seed']))]=r
missing=[(st,w,s) for st in ('45','48','51') for w in W for s in SEEDS if (st,w,s) not in R]
print('rows of the last third:',len(R),'of 324; missing:',missing or 'none')
def ms(v):
    n=len(v); m=sum(v)/n; return m,math.sqrt(sum((x-m)**2 for x in v)/(n-1)/n) if n>1 else 0.0
def by_seed(new,old,col,worlds): return [sum(float(R[(new,w,s)][col])-float(R[(old,w,s)][col]) for w in worlds)/len(worlds) for s in SEEDS]
def say(m,e): return f'{m:+8.3f} ± {e:.3f} ({m/e if e else 0:+.1f} errors)'
def level(st,col,worlds): return sum(float(R[(st,w,s)][col]) for w in worlds for s in SEEDS)/len(worlds)/len(SEEDS)
NAMED=[('health_lost',W),('trips_led',W),('newcomers',W[:2])]
print('\nTHE THREE NAMED MEASURES: 51 acts less 45, 36 seeds, the worlds of a seed averaged first')
for col,worlds in NAMED:
    m,e=ms(by_seed('51','45',col,worlds)); word='SHOWN' if abs(m)>LINE*e else 'not shown'
    print(f'  {col:12s} {say(m,e)} {word} (two and a half errors asked, {LINE*e:.3f}; with 45, 48 and 51 acts: '+', '.join(f'{level(st,col,worlds):.2f}' for st in ('45','48','51'))+')')
print('\nPRINTED AND DECIDING NOTHING')
for new,old in (('48','45'),('51','48')):
    for col,worlds in NAMED: m,e=ms(by_seed(new,old,col,worlds)); print(f'  the step {old} to {new}: {col:12s} {say(m,e)}')
for w in W:
    for col,worlds in NAMED:
        if w in worlds: m,e=ms(by_seed('51','45',col,[w])); print(f'  {w:15s} {col:12s} {say(m,e)}')
for col in ('deaths','items_with_proven_deed','ways_of_doing_in_100','abilities_in_100','new_shapes'): m,e=ms(by_seed('51','45',col,W)); print(f'  all worlds      {col:24s} {say(m,e)}')
