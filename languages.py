"""Prepare offline resources only on the build host."""
import re,json,tarfile,subprocess,sys,unicodedata
from pathlib import Path
def generate():
    dest=Path('out/data')
    dest.mkdir(parents=True,exist_ok=True)
    from urllib.request import urlopen
    source=urlopen("https://www.unicode.org/Public/emoji/latest/emoji-test.txt",timeout=45).read().decode()
    assert "# Version: 18.0" in source
    data=[]
    for line in source.splitlines():
        if line.startswith('# group: '):group=line[9:].strip()
        if '; fully-qualified' not in line:continue
        value=''.join(chr(int(c,16)) for c in line.split(';')[0].split())
        _,version,label=line.split('#',1)[1].strip().split(' ',2)
        data.append('\t'.join([group,version,value,label]))
    assert len(data)>3700 and any('\tE18.0\t' in item for item in data)
    (dest/'emoji.txt').write_text('\n'.join(data))
    print('Emoji sequences',len(data))
    try:
        from wordfreq import top_n_list,available_languages
    except ImportError:
        subprocess.run([sys.executable,'-m','pip','install','--quiet','--target','out/packages','wordfreq==3.1.1'],check=True)
        sys.path.insert(0,str(Path('out/packages').resolve()))
        from wordfreq import top_n_list,available_languages
    def valid(w):
        return 2<=len(w)<=24 and all(unicodedata.category(c)[0] in 'LM' for c in w)
    (dest/"phrases.txt").write_bytes(Path("phrases.txt").read_bytes())
    (dest/'roman.txt').write_text(' '.join(line.split()[0] for line in Path('hindi.txt').read_text().splitlines()))
    langs=set(available_languages())
    for lang in sorted(langs):
        count=40000 if lang=='en' else 6500
        words=[w for w in top_n_list(lang,count) if valid(w)]
        if lang=='en':
            (dest/'en.txt').write_text('\n'.join(words[:6500]))
            ranked=Path('words.txt').read_text().split()+[w for w in words if w.isascii() and w.islower()][:16000]
            (dest/'taps.txt').write_text(' '.join(dict.fromkeys(ranked)))
            Path('out/english.txt').write_text(' '.join(w for w in words if w.isascii()))
        else:
            (dest/(lang+'.txt')).write_text('\n'.join(words))
    pack=subprocess.check_output(['npm','pack','--ignore-scripts','--silent','cldr-misc-full@46.1.0'],cwd='out',text=True).strip()
    scripts={}
    with tarfile.open('out/'+pack) as f:
        for item in f:
            if item.name.endswith('/LICENSE') or item.name.endswith('/LICENSE.txt'):
                (dest/'UNICODE-LICENSE.txt').write_bytes(f.extractfile(item).read())
            if not item.name.endswith('/characters.json'):continue
            loc=item.name.split('/')[-2]
            if '-' in loc and (len(loc.split('-')[-1])!=4 or loc.count('-')>1):continue
            data=next(iter(json.load(f.extractfile(item))['main'].values()))['characters']
            pattern=data.get('exemplarCharacters','').strip('[]')
            # A space-separated run may contain multiple letters. Only braced
            # sequences denote a single multi-codepoint key.
            letters=[m[0].strip('{}') for m in re.finditer(r'\{[^}]+\}|[^\s{}]',pattern)]
            if letters:scripts[loc]=' '.join(letters)
    assert 'hi' in scripts and 'en' in scripts and len(scripts)>200
    assert {'a','à','â','ç','é'}<=set(scripts['fr'].split())
    assert 'た' in scripts['ja'].split() and 'ਸ' in scripts['pa'].split()
    if not (dest/'UNICODE-LICENSE.txt').exists():
        from urllib.request import urlopen
        (dest/'UNICODE-LICENSE.txt').write_bytes(urlopen('https://www.unicode.org/license.txt').read())
    (dest/'languages.json').write_text(json.dumps(scripts,ensure_ascii=False))
    (dest/'NOTICE.txt').write_text(Path('NOTICE.md').read_text())
    print('Offline languages:',len(scripts),'word lists:',sorted(langs),flush=True)
if __name__=='__main__': generate()
