"""Prepare offline resources only on the build host."""
import json,tarfile,subprocess,sys,unicodedata
from pathlib import Path
def generate():
    dest=Path('out/data')
    dest.mkdir(parents=True,exist_ok=True)
    try:
        from wordfreq import top_n_list,available_languages
    except ImportError:
        subprocess.run([sys.executable,'-m','pip','install','--quiet','--target','out/packages','wordfreq==3.1.1'],check=True)
        sys.path.insert(0,str(Path('out/packages').resolve()))
        from wordfreq import top_n_list,available_languages
    def valid(w):
        return 2<=len(w)<=24 and all(unicodedata.category(c)[0] in 'LM' for c in w)
    langs=set(available_languages())
    for lang in sorted(langs):
        count=40000 if lang=='en' else 6500
        words=[w for w in top_n_list(lang,count) if valid(w)]
        if lang=='en':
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
            letters=data.get('exemplarCharacters','').strip('[]').replace('{','').replace('}','').split()
            if letters:scripts[loc]=' '.join(letters)
    assert 'hi' in scripts and 'en' in scripts and len(scripts)>200
    if not (dest/'UNICODE-LICENSE.txt').exists():
        from urllib.request import urlopen
        (dest/'UNICODE-LICENSE.txt').write_bytes(urlopen('https://www.unicode.org/license.txt').read())
    (dest/'languages.json').write_text(json.dumps(scripts,ensure_ascii=False))
    (dest/'NOTICE.txt').write_text(Path('NOTICE.md').read_text())
    print('Offline languages:',len(scripts),'word lists:',sorted(langs),flush=True)
if __name__=='__main__': generate()
