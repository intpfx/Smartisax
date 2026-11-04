# Offline tests only: all device-facing executables are mocks.
import pathlib,tempfile,subprocess,os,json,shutil,hashlib,sys
source=pathlib.Path(__file__).resolve().parents[1];root=pathlib.Path(tempfile.mkdtemp(prefix='smartisax-device-guard-tests-'));d=root/'mocks';d.mkdir();bin=d/'bin';bin.mkdir();log=d/'calls';tests=[]
mock='''#!/usr/bin/env python3
import sys,os,json
n=os.path.basename(sys.argv[0]);a=sys.argv[1:]
with open(os.environ['MOCK_LOG'],'a') as f:f.write(json.dumps([n,*a])+'\\n')
if n=='adb':
 if a and a[0]=='devices':print('List of devices attached\\n'+os.environ.get('MOCK_DEVICES',''))
 elif a[:2]==['-s','MOCK_USB'] and a[2:4]==['shell','getprop']:
  print({'sys.boot_completed':'1','ro.boot.slot_suffix':'_b','init.svc.bootanim':'stopped','ro.boot.verifiedbootstate':'orange'}.get(a[4],''))
elif n=='fastboot':
 if a==['devices']:print('MOCK_USB fastboot')
 elif len(a)>3 and a[2]=='getvar':print(a[3]+': '+{'current-slot':os.environ.get('MOCK_SLOT','b'),'unlocked':os.environ.get('MOCK_UNLOCKED','yes'),'is-userspace':os.environ.get('MOCK_USERSPACE','no')}[a[3]])
'''
mock=mock.replace('#!/usr/bin/env python3', '#!'+sys.executable, 1)
for n in ['adb','fastboot','scrcpy']:(bin/n).write_text(mock);(bin/n).chmod(0o755)
base={**os.environ,'PATH':str(bin)+':/usr/bin:/bin','MOCK_LOG':str(log),'MOCK_DEVICES':'MOCK_USB device\n192.0.2.10:5555 device'}
for k in ['SERIAL','WIRELESS_SERIAL']:base.pop(k,None)
def run(name,script,args,env,expected,check):
 log.write_text('');r=subprocess.run(['bash',str(script),*args],env={**base,**env},capture_output=True,text=True,timeout=10);calls=[json.loads(x) for x in log.read_text().splitlines()];ok=(r.returncode==0)==expected and check(calls);tests.append({'name':name,'passed':ok,'returncode':r.returncode,'calls':calls});assert ok,(name,r.stderr,calls)
mirror=source/'tools/r2-mirror.sh'
run('mirror missing target refuses despite wireless device',mirror,[],{},False,lambda c:not c)
run('mirror placeholder refuses',mirror,['usb'],{'SERIAL':'REDACTED_DEVICE_SERIAL'},False,lambda c:not c)
run('mirror explicit USB selects only USB',mirror,['usb'],{'SERIAL':'MOCK_USB'},True,lambda c:c[-1]==['scrcpy','-s','MOCK_USB'])
run('mirror wrong USB does not fallback',mirror,['auto'],{'SERIAL':'ABSENT','WIRELESS_SERIAL':'192.0.2.10:5555'},False,lambda c:all(x[0]=='adb' and x[1]=='devices' for x in c))
run('mirror explicit wireless selects only target',mirror,['wireless'],{'WIRELESS_SERIAL':'192.0.2.10:5555'},True,lambda c:c[-1]==['scrcpy','-s','192.0.2.10:5555'])
run('mirror wrong wireless refuses',mirror,['wireless'],{'WIRELESS_SERIAL':'192.0.2.11:5555'},False,lambda c:all(x[0]=='adb' and x[1]=='devices' for x in c))
run('mirror no connect target refuses',mirror,['connect-wireless'],{},False,lambda c:not c)
run('mirror explicit auto wireless permitted',mirror,['auto'],{'WIRELESS_SERIAL':'192.0.2.10:5555'},True,lambda c:c[-1]==['scrcpy','-s','192.0.2.10:5555'])
run('root default status refuses without shell',source/'tools/r2-root.sh',['status'],{},False,lambda c:all(x[0]=='adb' and x[1]=='devices' for x in c))
run('root explicit target status uses selected serial',source/'tools/r2-root.sh',['status'],{'SERIAL':'MOCK_USB'},True,lambda c:any(x[:4]==['adb','-s','MOCK_USB','shell'] for x in c))
# Copy only the flash engine; all dependent artifacts and commands are inert mocks.
f=d/'fixture';(f/'tools').mkdir(parents=True);(f/'hard-rom/build').mkdir(parents=True)
engine=f/'tools/flash.sh';shutil.copy2(source/'tools/r2-live-flash-sidebar-kotlin-rewrite-5.sh',engine)
for n in ['r2-live-flash-preflight.sh','r2-verify-sidebar-kotlin-rewrite-5-device.sh']:
 p=f/'tools'/n;p.write_text('#!/bin/sh\nexit 0\n');p.chmod(0o755)
img=f/'hard-rom/build/super-otatrust-v0.sidebar-kotlin-rewrite.5.sparse.img';img.write_bytes(b'inert mock image');sha=hashlib.sha256(img.read_bytes()).hexdigest();env={'SERIAL':'MOCK_USB','EXPECTED_IMAGE_SHA256':sha};phrase='确认刷入 v0.sidebar-kotlin-rewrite.5 B 槽'
run('flash no approval refuses before any device command',engine,[],env,False,lambda c:not c)
run('flash wrong hash refuses before device command',engine,['--confirm',phrase],{**env,'EXPECTED_IMAGE_SHA256':'0'*64},False,lambda c:not c)
for key,value in [('MOCK_SLOT','a'),('MOCK_UNLOCKED','no'),('MOCK_USERSPACE','yes')]:
 run('flash guard refuses '+key,engine,['--confirm',phrase],{**env,key:value},False,lambda c:not any('flash' in x or 'erase' in x for x in c))
run('flash mock happy path keeps explicit target and ordering',engine,['--confirm',phrase],env,True,lambda c:[x[3] for x in c if x[0]=='fastboot' and len(x)>3 and x[3] in ['flash','erase','reboot']]==['flash','erase','reboot'] and all(x[2]=='MOCK_USB' for x in c if len(x)>2 and x[1]=='-s'))
(root/'mock-review-results.json').write_text(json.dumps(tests,indent=2));print(json.dumps({'tests':len(tests),'passed':sum(x['passed'] for x in tests),'real_device_access':False}))
