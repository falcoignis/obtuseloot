# The rows out of the output, into the files the verdict (rows/, long/) and reading.py (states/, views.csv) want.   python3 rows.py <output> [first seed] [last seed]
import csv,os,re,sys
B=sys.argv[1]; here=os.path.dirname(os.path.abspath(__file__)); W=('changing-doing','living-doing','steady-doing'); SEEDS=range(2801,2873); lost=[]
head=open(here+'/../registered-2026-12-30-twentieth/changing-doing-24000-turns-seeds-from-2401.csv').readline()
def lines(part,state,w,s):
    f=f'{B}/{part}/{state}/{w}-{s}.out'; got=open(f).read().splitlines() if os.path.exists(f) else []
    if not any(l.startswith('row ') for l in got): lost.append((part,state,w,s))
    return got
def write(path,rows):
    os.makedirs(os.path.dirname(here+'/'+path),exist_ok=True); open(here+'/'+path,'w').write(head+''.join(r+'\n' for r in rows))
rows=lambda ls: [l[4:] for l in ls if l.startswith('row ')]
KINDS=('walk','walk led','view unasked','view on purpose','hang','resting','left')
seen=[]
def count(state,ls):
    for l in ls:
        if l.startswith('count,'):
            _,world,arm,seed,players,rest=l.split(',',5); n={k:int(v) for k,v in re.findall(r'([^{},=]+)=(\d+)',rest.replace(', ',','))}
            seen.append([state,world,arm,seed,players]+[n.get(k,0) for k in KINDS]+[sum(v for k,v in n.items() if k.startswith('begun '))])
for w in W:
    short={s:lines('short','nobody',w,s) for s in range(2801,2813)}
    for a in (2801,2807): write(f'rows/{w}-24000-turns-seeds-from-{a}.csv',[r for s in range(a,a+6) for r in rows(short[s])])
    write(f'long/{w}-72000-turns-seeds-from-2801.csv',[r for s in range(2801,2807) for r in rows(lines('long','nobody',w,s))])
    for state in ('nobody','counts','ignored'):
        kept=[]
        for s in SEEDS:
            if state=='nobody' and s in short: got=short[s]
            elif state=='nobody' and w!='living-doing': continue
            else: got=lines('states',state,w,s)
            count(state,got); kept+=[r for r in rows(got) if r.split(',')[2] in ('selection','neutral','redrawn','kit')]
        write(f'states/{state}-{w}-24000-turns-seeds-from-2801.csv',kept)
with open(here+'/views.csv','w') as out:
    c=csv.writer(out,lineterminator='\n'); c.writerow(['state','world','arm','seed','players']+[k.replace(' ','_') for k in KINDS]+['begun']); c.writerows(seen)
print('jobs without rows:',lost)
