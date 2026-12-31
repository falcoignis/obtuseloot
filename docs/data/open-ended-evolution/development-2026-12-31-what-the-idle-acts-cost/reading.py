# Development looks, seeds 9001 to 9024: one state less another, last third, seed by seed. python3 reading.py rows.csv "state" "reference"
import csv,math,sys
R={}
for r in csv.DictReader(open(sys.argv[1])): R[r['state'],r['world'],int(r['seed']),r['third']]=r
def ms(v): m=sum(v)/len(v); return m,math.sqrt(sum((x-m)**2 for x in v)/(len(v)-1)/len(v))
state,ref=sys.argv[2:4]; W=('changing-doing','living-doing')
M=('health_lost','trips_led','newcomers','wants_met','deaths','abilities_that_do','ways_of_doing_in_100','new_ways_of_doing','new_shapes','kinds_served')
for name,worlds in (('changing',W[:1]),('living',W[1:]),('both',W)):
    print(name)
    for m in M:
        if m not in next(iter(R.values())): continue
        v=[sum(float(R[state,w,s,'3'][m])-float(R[ref,w,s,'3'][m]) for w in worlds)/len(worlds) for s in range(9001,9025)]
        a,e=ms(v); base=sum(float(R[ref,w,s,'3'][m]) for w in worlds for s in range(9001,9025))/24/len(worlds)
        print(f'  {m:22s} {base:8.2f} {a:+8.3f} ± {e:.3f} {"*" if abs(a)>2*e else ""}')
