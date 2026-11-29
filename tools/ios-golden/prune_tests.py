import re,sys,glob
BAD=['UIFont','WordSafeText','FontRegistrar','RosaryBeadsFallPlayer','RosaryGeometry','RosaryBead','ArtCatalog','AppLanding','AuthStore','UIImage','UIColor','AppTheme','ThemePalette']+sys.argv[1:]
removed=[]
for p in glob.glob('/workspace/android/ios-logic-harness/Tests/RosaryGuideTests/*.swift'):
    s=open(p).read()
    out=[];i=0
    pat=re.compile(r'\n(    (?:@MainActor\s+)?(?:private |fileprivate )?(?:static )?func (\w+)[^{]*\{)')
    pos=0
    while True:
        m=pat.search(s,pos)
        if not m: out.append(s[pos:]);break
        start=m.start(1)
        # find matching brace
        j=m.end(1);depth=1
        while depth>0 and j<len(s):
            c=s[j]
            if c=='{':depth+=1
            elif c=='}':depth-=1
            j+=1
        body=s[start:j]
        out.append(s[pos:start])
        if any(re.search(r'\b'+b+r'\b',body) for b in BAD):
            removed.append(p.split('/')[-1]+':'+m.group(2))
        else:
            out.append(body)
        pos=j
    open(p,'w').write(''.join(out))
print('\n'.join(removed))
