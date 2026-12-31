#!/usr/bin/env python3
"""Compare APK ZIP entry content, ignoring only standard JAR signature entries.
This is not a certificate of safety; review source and signing separately."""
import hashlib, sys, zipfile, re
def content(path):
    with zipfile.ZipFile(path) as z:
        result={}
        for i in z.infolist():
            if i.is_dir(): continue
            if re.fullmatch(r"META-INF/(?:MANIFEST\.MF|[^/]+\.(?:SF|RSA|DSA|EC))",i.filename,re.I): continue
            if i.filename in result: raise ValueError(f"duplicate entry: {i.filename}")
            result[i.filename]=hashlib.sha256(z.read(i)).hexdigest()
        return result
if __name__=="__main__":
    if len(sys.argv)!=3: raise SystemExit("usage: verify_payload.py unsigned.apk signed.apk")
    a,b=map(content,sys.argv[1:])
    if a!=b:
        print("Mismatch:", sorted(k for k in a.keys()|b.keys() if a.get(k)!=b.get(k)))
        raise SystemExit(1)
    print(f"PASS: all {len(a)} non-signature APK entries are byte-identical")
    for k,v in sorted(a.items()): print(v,k)
