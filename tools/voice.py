import gzip, hashlib, json, sys, urllib.request, urllib.parse
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
"""Pin the voice models to one exact version with checksums. Usage: voice.py ASSETS_FOLDER"""
COMMIT = "c2e03f26442ab2e4b9e14c3919a85eede2f86d84"
HOST = f"https://raw.githubusercontent.com/dkaraush/tinyasr/{COMMIT}/models/"
MODELS = {"en-es-it-pt": "en es pt it", "hi-mr-ur": "hi ur", "fr-de": "fr de", "ar": "ar", "bn": "bn", "en-ru-uk": "ru uk",
          "id-ms": "id", "ja": "ja", "zh": "zh", "tr-az": "tr", "vi": "vi", "ko": "ko"}
def pin(job):
    name, file, languages = job
    data = urllib.request.urlopen(HOST + file, timeout=90).read()
    if len(sys.argv) > 2 and name in ("en-es-it-pt", "hi-mr-ur", "vad"):
        Path(sys.argv[2]).mkdir(parents=True, exist_ok=True)
        (Path(sys.argv[2]) / ("vad" if name == "vad" else name + ".tzf")).write_bytes(gzip.decompress(data))
    return "\t".join((name, languages, HOST + file, str(len(data)), hashlib.sha256(data).hexdigest()))
jobs = [("vad", "silero_vad.onnx.gz", "")] + [(n, f"{n}.tzf.gz", l) for n, l in MODELS.items()]
with ThreadPoolExecutor(5) as pool:
    rows = list(pool.map(pin, jobs))
out = Path(sys.argv[1]) / "voice"
out.mkdir(exist_ok=True)
(out / "models.txt").write_text("\n".join(rows), "utf8", newline="\n")
print(len(rows), "files,", round(sum(int(r.split("\t")[3]) for r in rows) / 1e6), "MB in all")
