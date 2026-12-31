# Out of the raw output into the two files that are kept.   python3 gather.py folder-with-the-output
import csv,glob,os,re,sys
B=sys.argv[1]; here=os.path.dirname(os.path.abspath(__file__))
head=open(here+'/../registered-2026-12-30-twentieth/changing-doing-24000-turns-seeds-from-2401.csv').readline()
with open(here+'/no-views-24000-turns-seeds-from-2701.csv','w') as out:
    out.write(head)
    for w in ('changing-doing','living-doing','steady-doing'):
        for s in range(2701,2737): out.writelines(l[4:] for l in open(f'{B}/no-views/no-views/{w}-{s}.out') if l.startswith('row '))
KINDS=('walk','walk led','view unasked','view on purpose','hang','resting')
with open(here+'/player-turns-last-third.csv','w') as out:
    w=csv.writer(out,lineterminator='\n'); w.writerow(['state','world','arm','seed','players']+[k.replace(' ','_') for k in KINDS]+['unasked_views_begun','unasked_view_ticks'])
    for f in sorted(glob.glob(B+'/counted/*/*.out')+glob.glob(B+'/no-views/*/*.out')):
        state=f.split('/')[-2]
        for l in open(f):
            if not l.startswith('count,'): continue
            _,world,arm,seed,players,rest=l.rstrip('\n').split(',',5); n={k:int(v) for k,v in re.findall(r'([^{},=]+)=(\d+)',rest.replace(', ',','))}
            w.writerow([state,world,arm,seed,players]+[n.get(k,0) for k in KINDS]+[sum(v for k,v in n.items() if k.startswith('begun ')),sum(v for k,v in n.items() if k.startswith('ticks '))])
