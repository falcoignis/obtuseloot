# Each rule alone and both, 54 acts, less neither, seeds 2601 to 2672, last third, the worlds of a seed averaged first.   python3 reading.py [folder of the twenty-second run's four states]
import csv,glob,math,os,sys
here=os.path.dirname(os.path.abspath(__file__)); four=sys.argv[1] if len(sys.argv)>1 else here+'/../registered-2026-12-31-twenty-second/four-states'
FILES={'neither':four+'/54-acts-without-the-rules-*.csv','both':four+'/54-acts-with-the-rules-*.csv','first alone':here+'/54-first-alone-*.csv','second alone':here+'/54-second-alone-*.csv'}
W=['changing-doing','living-doing','steady-doing']; S=range(2601,2673); R={}
for state,files in FILES.items():
    for f in glob.glob(files):
        for r in csv.DictReader(open(f)):
            if r['arm']=='selection' and r['third']=='3': R[state,r['world'],int(r['seed'])]=r
def series(state,col,worlds): return [sum(float(R[state,w,s][col]) for w in worlds)/len(worlds) for s in S]
def ms(v): m=sum(v)/len(v); return m,math.sqrt(sum((x-m)**2 for x in v)/(len(v)-1)/len(v))
COLS=[('health_lost',W),('trips_led',W),('wants_met',W),('newcomers',W[:2]),('ways_of_doing_in_100',W),('new_ways_of_doing',W),('new_shapes',W),('kinds_served',W),('abilities_in_100',W),('items_with_proven_deed',W),('abilities_that_do',W)]
for name,only in [('all worlds',None)]+[(w,[w]) for w in W]:
    print(name)
    for col,worlds in COLS:
        if only: worlds=[w for w in worlds if w in only]
        if not worlds: continue
        base=series('neither',col,worlds); level=sum(base)/72; line=f'  {col:22s} {level:8.2f}'
        for state in ('first alone','second alone','both'):
            m,e=ms([a-b for a,b in zip(series(state,col,worlds),base)]); line+=f' | {state} {m:+7.2f} ± {e:.2f} {m/e:+5.1f} {m/level:+6.1%}'
        print(line)
gain={x:ms([a-b for a,b in zip(series(x,'trips_led',W),series('neither','trips_led',W))])[0] for x in ('first alone','second alone','both')}
ways={x:ms([a-b for a,b in zip(series(x,'ways_of_doing_in_100',W),series('neither','ways_of_doing_in_100',W))])[0] for x in gain}
order=sorted(('first alone','second alone'),key=lambda x:-ways[x]); chosen=next((x for x in order if gain[x]>=gain['both']/2),'none')
print('share of the gain in trips led:',{x:f'{gain[x]/gain["both"]:.0%}' for x in order},'; loses less in ways of doing:',order[0],'; CANDIDATE:',chosen)
m,e=ms([a-b for a,b in zip(series('first alone','ways_of_doing_in_100',W),series('second alone','ways_of_doing_in_100',W))]); print(f'first less second in ways of doing: {m:+.2f} ± {e:.2f}')
