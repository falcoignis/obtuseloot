# Out of the raw output into the two files that are kept.   python3 gather.py folder-with-the-output
import csv,glob,os,re,sys
B=sys.argv[1]; here=os.path.dirname(os.path.abspath(__file__)); W=('changing-doing','living-doing','steady-doing')
head=open(here+'/../registered-2026-12-30-twentieth/changing-doing-24000-turns-seeds-from-2401.csv').readline()
KINDS=('walk','walk led','view unasked','view on purpose','hang','resting')
turns=csv.writer(open(here+'/player-turns-last-third.csv','w'),lineterminator='\n'); turns.writerow(['state','world','arm','seed','players']+[k.replace(' ','_') for k in KINDS]+['unasked_views_begun','unasked_view_ticks'])
for state in ('before','after'):
    with open(f'{here}/{state}-24000-turns-seeds-from-9001.csv','w') as out:
        out.write(head)
        for w in W:
            for s in range(9001,9025):
                for l in open(f'{B}/look/{state}/{w}-{s}.out'):
                    if l.startswith('row '): out.write(l[4:])
                    if l.startswith('count,'):
                        _,world,arm,seed,players,rest=l.rstrip('\n').split(',',5); n={k:int(v) for k,v in re.findall(r'([^{},=]+)=(\d+)',rest.replace(', ',','))}
                        turns.writerow([state,world,arm,seed,players]+[n.get(k,0) for k in KINDS]+[sum(v for k,v in n.items() if k.startswith('begun ')),sum(v for k,v in n.items() if k.startswith('ticks '))])
