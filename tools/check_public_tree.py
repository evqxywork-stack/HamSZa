#!/usr/bin/env python3
"""Fail closed on unexpected public source paths; contents still need review."""
import re, stat, subprocess, sys, zipfile
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
ROOT_FILES = {'.gitignore', 'README.md', 'build.sh', 'verify_payload.py', 'SECURITY.md', 'CONTRIBUTING.md', 'LICENSE', 'LICENSE-DRAFT.md'}
DOCS = {'ADDITIONAL-SAMPLES.md','BYTECODE-ANALYSIS.md','CONFIG-SCAN.md','COVERAGE-AUDIT.md','DETECTION-PACKS.md','FOLDER-SNAPSHOTS.md','GAME-INTEGRITY-CATALOG.md','INTEGRITY-CATALOG.md','LOG-TIMELINE.md','MANIFEST-PERMISSIONS.txt','MODERATOR-CASES.md','PAYLOAD-COMPARISON.txt','PUBLIC-SAMPLES.md','SECURITY.md','SHA256SUMS.txt','SIGNATURE-VERIFICATION.txt','TEST-RESULTS.txt','USER-GUIDE-EN.txt','USER-GUIDE-RU.txt','RELEASE-CHECKLIST.md','CROSS-SOURCE-EVIDENCE.md','PARSER-HARDENING.md','hamsza-icon.svg'}
REVIEWED = {'.github/workflows/ci.yml','.github/ISSUE_TEMPLATE/bug_report.yml','packs/hamsza-1.mgpack','packs/hamsza-2.mgpack','src/main/AndroidManifest.xml','tests/run.sh','tests/tools/FuzzyCatalogGenerator.java','tools/PackSigning.java','tools/check_public_tree.py'}
REQUIRED = {'README.md','build.sh','tests/run.sh','src/main/AndroidManifest.xml','SECURITY.md','CONTRIBUTING.md','.github/workflows/ci.yml','tools/check_public_tree.py'}
def allowed(name):
    return name in ROOT_FILES or name in REVIEWED or (name.startswith('docs/') and name[5:] in DOCS) or bool(re.fullmatch(r'src/main/java/dev/modguard/[A-Za-z0-9_]+\.java|src/main/res/[a-z_0-9-]+/[A-Za-z0-9_]+\.xml|tests/[A-Za-z0-9_]+\.java', name))
def archive(path):
    with zipfile.ZipFile(path) as z:
        names = set()
        for item in z.infolist():
            name=item.filename
            if name in names or not allowed(name) or stat.S_ISLNK(item.external_attr >> 16) or item.is_dir():
                raise SystemExit("Unreviewed archive entry: "+name)
            names.add(name)
        if not REQUIRED.issubset(names) or not ({'LICENSE','LICENSE-DRAFT.md'} & names):
            raise SystemExit("Required files missing")
        if z.testzip() is not None: raise SystemExit("Archive checksum failed")
        print(f"PASS: {len(names)} reviewed archive paths")
def create(path):
    paths = sorted(p for p in ROOT.rglob('*') if p.is_file() and allowed(p.relative_to(ROOT).as_posix()))
    if any(p.is_symlink() or any(parent.is_symlink() for parent in p.parents if parent!=ROOT) for p in paths):
        raise SystemExit("Symbolic link in source")
    with zipfile.ZipFile(path,'x',compression=zipfile.ZIP_DEFLATED) as z:
        for p in paths:z.write(p,p.relative_to(ROOT).as_posix())
    archive(path)
def main():
    if len(sys.argv)==3 and sys.argv[1]=='--archive':archive(sys.argv[2]);return
    if len(sys.argv)==3 and sys.argv[1]=='--create':create(sys.argv[2]);return
    if len(sys.argv)!=1:raise SystemExit("usage: check_public_tree.py [--archive ZIP|--create ZIP]")
    names=subprocess.check_output(['git','-C',str(ROOT),'ls-files','-z']).decode('utf-8','strict').split('\0')
    files={n for n in names if n}
    if not REQUIRED.issubset(files) or not ({'LICENSE','LICENSE-DRAFT.md'} & files):raise SystemExit("Required tracked source missing")
    bad=[n for n in files if not allowed(n) or (ROOT/n).is_symlink() or not (ROOT/n).is_file()]
    if bad:raise SystemExit("Unexpected tracked paths: "+", ".join(sorted(bad)))
    print("PASS: reviewed tracked source inventory; content review remains required")
if __name__=='__main__':main()
