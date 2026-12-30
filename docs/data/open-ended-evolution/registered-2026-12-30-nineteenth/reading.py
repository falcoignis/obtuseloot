# What is read from the nineteenth registered run, as fixed in writing before it: 51 acts less the same without its six
# newest, changing world, last third, seed by seed; shown past two and a quarter errors.
import csv,math,sys
D=sys.argv[1] if len(sys.argv)>1 else '.'; SEEDS=range(2201,2345); LINE=2.25
R={}
for state in ('with','without'):
    for r in csv.DictReader(open(f'{D}/{state}-the-six-changing-doing-24000-turns-seeds-from-2201.csv')):
        if r['arm']=='selection': R[(state,int(r['seed']),r['third'])]=r
missing=[(st,s) for st in ('with','without') for s in SEEDS if (st,s,'3') not in R]
print('rows of the last third:',sum(k[2]=='3' for k in R),'of 288; missing:',missing or 'none')
def diff(col,third='3'): return [float(R[('with',s,third)][col])-float(R[('without',s,third)][col]) for s in SEEDS]
def ms(v): n=len(v); m=sum(v)/n; return m,math.sqrt(sum((x-m)**2 for x in v)/(n-1)/n)
def level(st,col,third='3'): return sum(float(R[(st,s,third)][col]) for s in SEEDS)/len(SEEDS)
def say(col,third='3'): m,e=ms(diff(col,third)); return m,e,f'{m:+8.3f} ± {e:.3f} ({m/e if e else 0:+.2f} errors; without the six {level("without",col,third):.2f}, with {level("with",col,third):.2f})'
print('\nTHE TWO NAMED MEASURES: with the six less without them, 144 seeds')
for col in ('newcomers','health_lost'):
    m,e,text=say(col); print(f'  {col:12s} {text} {"SHOWN" if abs(m)>LINE*e else "not shown"} (two and a quarter errors: {LINE*e:.3f}); seeds with fewer {sum(x<0 for x in diff(col))}, more {sum(x>0 for x in diff(col))}')
print('\nPRINTED AND DECIDING NOTHING')
for third in '12':
    for col in ('newcomers','health_lost'): print(f'  third {third}: {col:24s} {say(col,third)[2]}')
for col in ('trips_led','wants_met','deaths','items_with_proven_deed','ways_of_doing_in_100','abilities_in_100','working_parts','new_shapes'): print(f'  last third: {col:24s} {say(col)[2]}')
