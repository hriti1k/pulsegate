import pathlib, tempfile, unittest, subprocess, sys
from healing_worker import Worker
class PatchTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.repo=pathlib.Path(self.temp.name);self.w=Worker.__new__(Worker);self.w.c={'testTimeoutSeconds':20}
        self.w.git(self.repo,'init');self.w.git(self.repo,'config','user.name','Test');self.w.git(self.repo,'config','user.email','test@example.com')
        (self.repo/'src').mkdir();self.file=self.repo/'src/name.py';self.file.write_text('def name(value):\n    return value.strip()\n')
        self.w.git(self.repo,'add','.');self.w.git(self.repo,'commit','-m','fixture')
        self.rule={'filePath':'src/name.py','before':'return value.strip()','after':'return "" if value is None else value.strip()','testCommand':[sys.executable,'-c','from src.name import name; assert name(None)==""; assert name(" a ")=="a"']}
    def tearDown(self): self.temp.cleanup()
    def test_authorized_patch(self):
        base=self.w.test_patch(self.repo,self.rule);self.assertRegex(base,r'^[a-f0-9]{40}$');self.assertIn('value is None',self.file.read_text())
    def test_mismatched_base(self):
        with self.assertRaises(ValueError): self.w.test_patch(self.repo,self.rule,'0'*40)
        self.assertIn('return value.strip()',self.file.read_text())
    def test_wrong_pattern(self):
        with self.assertRaises(ValueError): self.w.test_patch(self.repo,{**self.rule,'before':'missing'})
    def test_failing_test(self):
        with self.assertRaises(subprocess.CalledProcessError):self.w.test_patch(self.repo,{**self.rule,'testCommand':[sys.executable,'-c','raise SystemExit(1)']})
    def test_reject_ambiguous_rule(self):
        self.w.c={'rules':[{'alertType':'ERROR_BURST','endpoint':'/different'}]}
        with self.assertRaises(ValueError):self.w.rule({'alertType':'ERROR_BURST','endpoint':'/api/name'})
if __name__=='__main__':unittest.main()
