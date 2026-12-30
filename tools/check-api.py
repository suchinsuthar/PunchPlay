#!/usr/bin/env python3
"""Lists every Android or Java function the app calls that is newer than Android 8 (26): check-api.py classes.jar android-sdk/platforms/android-36/data/api-versions.xml
Each one must stand behind a check of Build.VERSION.SDK_INT, else an older stereo would crash there."""
import re,subprocess,sys,xml.etree.ElementTree as X,zipfile
MIN=26
api={}
for c in X.parse(sys.argv[2]).getroot().findall('class'):
    s=int(str(c.get('since','1')).split('.')[0]); m={}; up=[]
    for k in c:
        v=int(str(k.get('since',s)).split('.')[0])
        if k.tag in('extends','implements'): up.append(k.get('name'))
        else: m[k.get('name')]=max(v,s)
    api[c.get('name')]=(s,m,up)
def since(cls,mem):
    if cls not in api: return None
    s,m,up=api[cls]
    if mem in m: return m[mem]
    r=[x for x in (since(u,mem) for u in up) if x]
    return min(r) if r else None
names=[n[:-6] for n in zipfile.ZipFile(sys.argv[1]).namelist() if n.endswith('.class')]
out=subprocess.run(['javap','-c','-p','-cp',sys.argv[1]]+names,capture_output=True,text=True).stdout
at='';new=set();unknown=set();n=0
for l in out.splitlines():
    if l.startswith('  ') and l.rstrip().endswith(';') and '(' in l and '//' not in l: at=l.strip()
    m=re.search(r'// (?:Interface)?(Method|Field) ([\w/$]+)\.("?[\w<>$]+"?):(\S+)',l)
    if not m: continue
    kind,cls,mem,sig=m.groups(); mem=mem.strip('"')
    if not cls.startswith(('android/','java/','org/json')): continue
    n+=1; v=since(cls,mem+sig if kind=='Method' else mem)
    if v is None: unknown.add(f'{cls}.{mem}{sig}')
    elif v>MIN: new.add(f'Android {v}: {cls}.{mem}  in {at[:90]}')
print(n,'calls checked'); print('\n'.join(sorted(new)) or 'none is newer than Android 8'); print('not in the list:',sorted(unknown) or 'none')
