"""Trusted local worker. Never executes server-supplied commands or unrestricted AI patches."""
import argparse, getpass, json, os, pathlib, re, subprocess, tempfile, time, urllib.request, urllib.error, uuid

class Worker:
    def __init__(self, config, email, password):
        self.c = config
        self.base = config['apiBase'].rstrip('/')
        if not (self.base.startswith('https://') or re.fullmatch(r'http://(localhost|127\.0\.0\.1):\d+', self.base)):
            raise ValueError('Use HTTPS or local development backend')
        self.project = str(uuid.UUID(config['projectId']))
        self.repo = config['repository']
        if not re.fullmatch(r'[A-Za-z0-9_-]+/[A-Za-z0-9_.-]+', self.repo): raise ValueError('Use owner/repo')
        self.local = pathlib.Path(config['localRepository']).resolve(strict=True)
        remote = self.git(self.local, 'remote', 'get-url', 'origin').strip()
        accepted = [f'https://github.com/{self.repo}', f'https://github.com/{self.repo}.git', f'git@github.com:{self.repo}.git',f'ssh://git@github.com/{self.repo}.git']
        if remote not in accepted: raise ValueError('Local origin does not match configured GitHub repository')
        self.token = None
        login = self.call('/api/auth/login', {'email':email,'password':password})
        self.token, self.refresh = login['token'], login['refreshToken']
    def call(self, path, body=None, retry=True):
        headers={'Content-Type':'application/json'}
        if self.token: headers['Authorization']='Bearer '+self.token
        req=urllib.request.Request(self.base+path, data=None if body is None else json.dumps(body).encode(), headers=headers)
        try:
            with urllib.request.urlopen(req,timeout=45) as r: return json.load(r)
        except urllib.error.HTTPError as e:
            if e.code==401 and self.token and retry:
                data=self.call('/api/auth/refresh',{'refreshToken':self.refresh},False)
                self.token,self.refresh=data['token'],data['refreshToken']
                return self.call(path,body,False)
            raise RuntimeError(f'API operation rejected ({e.code}): {path}') from None
    def run(self,cwd,args,timeout=180):
        # Commands originate exclusively from trusted local config or fixed Git commands.
        if not isinstance(args,list) or not args or not all(isinstance(x,str) and x for x in args): raise ValueError('Command must be a JSON array')
        env=os.environ.copy();env['GIT_TERMINAL_PROMPT']='0'
        return subprocess.run(args,cwd=cwd,env=env,check=True,timeout=timeout,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True).stdout
    def git(self,cwd,*args): return self.run(cwd,['git',*args])
    def overview(self): return self.call(f'/api/healing/{self.project}')
    def step(self,j,op,body=None): return self.call(f'/api/healing/{self.project}/jobs/{j["id"]}/{op}',body or {})
    def rule(self,j):
        rules=[r for r in self.c['rules'] if r['alertType']==j['alertType'] and r.get('endpoint') and r['endpoint']==j.get('endpoint')]
        if len(rules)!=1: raise ValueError('Exactly one explicit rule must match this alert category')
        r=rules[0]
        path=pathlib.PurePosixPath(r['filePath'])
        if path.is_absolute() or any(x.startswith('.') for x in path.parts) or '\\' in r['filePath'] or ':' in r['filePath']: raise ValueError('Unsafe rule path')
        if not r['before'] or not r['after'] or r['before']==r['after']: raise ValueError('Invalid rule')
        if not r.get('testCommand'): raise ValueError('Tests are required')
        return r
    def clone(self, dest):
        # Fetch from the independently verified local GitHub remote, not a server-provided URL.
        remote=self.git(self.local,'remote','get-url','origin').strip()
        self.git(self.local,'clone','--no-tags','--',remote,str(dest))
    def test_patch(self,dest,r,expected_base=None):
        base=self.git(dest,'rev-parse','HEAD').strip()
        if expected_base and base!=expected_base: raise ValueError('Base changed; requeue and review a fresh patch')
        original=dest/r['filePath']; path=original.resolve(strict=True)
        if not path.is_relative_to(dest.resolve()) or original.is_symlink() or not path.is_file(): raise ValueError('File must be within the temporary checkout')
        if self.git(dest,'ls-files','--',r['filePath']).strip()!=r['filePath']: raise ValueError('Only tracked files can be edited')
        raw=path.read_bytes();before=r['before'].encode();after=r['after'].encode()
        if raw.count(before)!=1: raise ValueError('Expected source pattern must occur exactly once; no guessing')
        patched=raw.replace(before,after,1);path.write_bytes(patched)
        self.run(dest,r['testCommand'],timeout=int(self.c.get('testTimeoutSeconds',300)))
        if path.read_bytes()!=patched or self.git(dest,'diff','--name-only').splitlines()!=[r['filePath']]: raise ValueError('Tests unexpectedly changed tracked source')
        return base
    def process(self,j):
        if j['repository']!=self.repo: return
        state=j['status']
        if state not in ('QUEUED','READY_AUTO','READY_APPROVED'): return
        r=self.rule(j)
        claimed=False
        try:
            if state=='QUEUED': self.step(j,'prepare');claimed=True
            else:
                if any(j.get(k)!=r[v] for k,v in [('filePath','filePath'),('beforeContent','before'),('afterContent','after')]): raise ValueError('Stored patch no longer matches explicit local rule')
            with tempfile.TemporaryDirectory(prefix='pulsegate-fix-') as tmp:
                dest=pathlib.Path(tmp)/'repo';self.clone(dest)
                base=self.test_patch(dest,r,j.get('baseCommit') if state!='QUEUED' else None)
                if state=='QUEUED':
                    result=self.step(j,'tested',{'filePath':r['filePath'],'beforeContent':r['before'],'afterContent':r['after'],'baseCommit':base,'ownerApprovedRule':str(bool(r.get('allowAutomatic',False))).lower()})
                    claimed=False
                    print(j['id'],result['status']);return
                if state=='READY_AUTO' and not r.get('allowAutomatic',False): raise ValueError('Automatic publication not authorized in local config')
                # Recheck saved preference immediately before claiming and again before push.
                self.step(j,'publish');claimed=True
                branch='pulsegate/fix-'+j['id']
                self.git(dest,'switch','-c',branch)
                self.git(dest,'add','--',r['filePath'])
                self.git(dest,'-c','user.name=PulseGate Worker','-c','user.email=pulsegate-worker@users.noreply.github.com','commit','-m','PulseGate: authorized tested fix')
                p=self.overview()['project']
                if p.get('healingPaused') or p.get('fixMode')=='SUGGEST' or p.get('healingRepository')!=self.repo or (state=='READY_AUTO' and p.get('fixMode')!='AUTO'): raise ValueError('Project stopped or preference changed; discarding local branch')
                self.git(dest,'push','origin',f'HEAD:refs/heads/{branch}')
                self.step(j,'published',{'branch':branch});claimed=False
                print('Published tested branch:',branch)
        except Exception:
            if claimed:
                try: self.step(j,'failed')
                except Exception: pass
            raise
    def tick(self):
        data=self.overview();p=data['project']
        if p.get('healingPaused') or p.get('fixMode','SUGGEST')=='SUGGEST' or p.get('healingRepository')!=self.repo: return
        for j in reversed(data['jobs']):
            try: self.process(j)
            except Exception as e: print('Job',j['id'],'not completed:',type(e).__name__,str(e) if isinstance(e,(ValueError,RuntimeError)) else 'Inspect trusted local repository/test setup')
    def close(self):
        try: self.call('/api/auth/logout',{'refreshToken':self.refresh})
        except Exception: pass

def main():
    ap=argparse.ArgumentParser();ap.add_argument('config');ap.add_argument('--watch',action='store_true');a=ap.parse_args()
    c=json.loads(pathlib.Path(a.config).read_text(encoding='utf-8'))
    w=Worker(c,input('PulseGate email: '),getpass.getpass('PulseGate password: '))
    try:
        while True:
            w.tick()
            if not a.watch:break
            time.sleep(30)
    finally:w.close()
if __name__=='__main__':main()
