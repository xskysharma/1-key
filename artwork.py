"""Prepare the colour glyphs once at build time, including ZWJ sequences."""
import hashlib, io, subprocess, sys, zipfile, struct
from urllib.request import urlopen
from pathlib import Path
def pack(dest):
    subprocess.check_call([sys.executable,'-m','pip','install','--target','out/artdeps','fonttools','pillow','uharfbuzz'])
    import site
    site.addsitedir('out/artdeps')
    import uharfbuzz as hb
    from fontTools.ttLib import TTFont
    from PIL import Image
    base='https://github.com/googlefonts/noto-emoji/releases/download/v2026-09-24-unicode18_0/'
    archive=dest.parent/'fonts.zip'
    subprocess.check_call(['curl','-fsSL','--retry','3',base+'Noto-3D-Emoji-Fonts.zip','-o',archive])
    assert hashlib.sha256(archive.read_bytes()).hexdigest()=='ff931ea940003559f25a63472092b0f5038b36ff2352c3c2e77649ee4aa599bf'
    with zipfile.ZipFile(archive) as z:
        names=[n for n in z.namelist() if n.endswith('.ttf') and not Path(n).name.startswith('.')]
        print(names,flush=True)
        binary=z.read('Noto-3D-128.ttf')
    (dest/'OFL.txt').write_bytes(urlopen('https://raw.githubusercontent.com/google/fonts/main/ofl/notocoloremoji/OFL.txt').read())
    face=TTFont(io.BytesIO(binary))
    print(face.keys(),flush=True)
    hbfont=hb.Font(hb.Face(binary))
    strike=max(face['sbix'].strikes.values(),key=lambda s:s.ppem).glyphs
    from collections import Counter
    print(Counter(g.graphicType for g in strike.values()),flush=True)
    offsets={}
    with (dest/'emoji.bin').open('wb') as out:
        idx=[]
        for row in (dest/'emoji.txt').read_text().splitlines():
            symbol=row.split('\t')[2]
            buf=hb.Buffer()
            buf.add_str(symbol)
            buf.guess_segment_properties()
            hb.shape(hbfont,buf)
            glyphs=[face.getGlyphName(i.codepoint) for i in buf.glyph_infos]
            images=[strike[g] for g in glyphs if g in strike and strike[g].graphicType]
            if not images or not buf.glyph_infos[0].codepoint:
                idx.append('-1 0')
                continue
            name=glyphs[0]
            if name not in offsets:
                glyph=images[0]
                if glyph.graphicType=='dupe':glyph=strike[glyph.referenceGlyphName]
                img=Image.open(io.BytesIO(glyph.imageData)).convert('RGBA')
                img.thumbnail((100,100),Image.Resampling.LANCZOS)
                b=io.BytesIO()
                img.save(b,'WEBP',quality=91)
                offsets[name]=f'{out.tell()} {b.tell()}'
                out.write(b.getvalue())
            idx.append(offsets[name])
        print(len(offsets),'3D glyphs',idx.count('-1 0'),'fallbacks',flush=True)
        assert len(offsets)>3000
        (dest/'emoji.idx').write_text('\n'.join(idx))
