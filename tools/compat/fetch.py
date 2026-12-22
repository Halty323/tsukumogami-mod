"""Lists what the client needs as a curl config, and writes the launch arguments."""
import json, os, sys, subprocess
root=os.environ.get('COMPAT_HOME','/home/user/compat')+'/client'
V='neoforge-26.4.1.5-beta'
def load(v): return json.load(open(f'{root}/versions/{v}/{v}.json'))
van,neo=load('26.4.1'),load(V)
def ok(rules):
    r=not rules
    for x in rules or []:
        o=x.get('os',{})
        m='features' not in x and o.get('name','linux')=='linux' and o.get('arch','x64') in('x64','x86_64')
        if m: r=x['action']=='allow'
    return r
want=[];cp=[]
for lib in neo['libraries']+van['libraries']:
    if not ok(lib.get('rules')): continue
    a=lib['downloads']['artifact']; p=f"{root}/libraries/{a['path']}"
    if p in cp: continue
    cp.append(p)
    if not os.path.exists(p): want.append((a['url'],p))
idx=f"{root}/assets/indexes/{van['assetIndex']['id']}.json"
if not os.path.exists(idx):
    os.makedirs(os.path.dirname(idx),exist_ok=True)
    subprocess.run(['curl','-sfo',idx,van['assetIndex']['url']],check=True)
seen=set()
for name,o in json.load(open(idx))['objects'].items():
    h=o['hash']
    if h in seen: continue
    seen.add(h)
    p=f"{root}/assets/objects/{h[:2]}/{h}"
    if not os.path.exists(p): want.append((f"https://resources.download.minecraft.net/{h[:2]}/{h}",p))
with open('/tmp/fetch.cfg','w') as f:
    for u,p in want: f.write(f'url="{u}"\noutput="{p}"\n')
print(len(want),'files')
def flat(args):
    out=[]
    for a in args:
        if isinstance(a,str): out.append(a)
        elif 'rules' in a and ok(a['rules']): out+= [a['value']] if isinstance(a['value'],str) else a['value']
    return out
cp.append(f"{root}/versions/26.4.1/26.4.1.jar")
json.dump({'jvm':flat(van['arguments']['jvm'])+flat(neo['arguments']['jvm']),'game':flat(van['arguments']['game'])+flat(neo['arguments']['game']),
 'main':neo['mainClass'],'cp':cp,'asset':van['assetIndex']['id'],'version':V},open(f'{root}/launch.json','w'),indent=1)
