# Out of the raw output into the files that are kept: the last third of every run, and where its new parts came from.   python3 gather.py folder-with-the-output
import csv,os,re,sys
B=sys.argv[1]; here=os.path.dirname(os.path.abspath(__file__))
head=open(here+'/../development-2026-12-31-crouching-out/rows.csv').readline().split(',',1)[1]
with open(here+'/rows.csv','w') as rows, open(here+'/drawn.csv','w') as drawn:
    rows.write('draw,acts,'+head); drawn.write('draw,acts,world,seed,near_by,otherwise,nothing_near_by\n')
    for draw in ('now','as-is','turned','half'):
        for acts in ('54','17'):
            for w in ('changing-doing','living-doing','steady-doing'):
                for s in range(9001,9073):
                    n=0
                    for l in open(f'{B}/{draw}-{acts}/{w}-{s}.out'):
                        if l.startswith('row ') and l.split(',')[4]=='3': rows.write(f'{draw},{acts},'+l[4:]); n+=1
                        if l.startswith('drawn,'):
                            k=dict((a,int(b)) for a,b in re.findall(r'(new part(?: from near by| otherwise|, nothing near by))=(\d+)',l))
                            drawn.write(f"{draw},{acts},{w},{s},{k.get('new part from near by',0)},{k.get('new part otherwise',0)},{k.get('new part, nothing near by',0)}\n")
                    assert n==1,(draw,acts,w,s)
