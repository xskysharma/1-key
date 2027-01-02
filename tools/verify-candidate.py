"""Check the APK payload before signing and again before upload. Run with Python 3."""
import re
import struct
import sys
import zipfile


def require(condition, name):
    if not condition:
        raise ValueError(name)


def elf(name, blob, machine):
    require(blob[:4] == b'\x7fELF' and blob[5] == 1, name)
    require(struct.unpack_from('<H', blob, 18)[0] == machine, name)
    wide = blob[4] == 2
    require(wide == (machine != 40), name)
    start, = struct.unpack_from('<Q' if wide else '<I', blob, 32 if wide else 28)
    size, count = struct.unpack_from('<HH', blob, 54 if wide else 42)
    segments = 0
    for i in range(count):
        row = struct.unpack_from('<II6Q' if wide else '<8I', blob, start + size*i)
        if row[0] == 1:
            segments += 1
            require(row[-1] >= (16384 if wide else 4096), name + ' LOAD alignment')
    require(segments > 0, name)


def verify(path):
    with zipfile.ZipFile(path) as apk:
        names = set(apk.namelist())
        require(len(names) == len(apk.infolist()) and apk.testzip() is None, 'ZIP contents')
        for item in ('dict/en.txt', 'dict/en-hi.txt', 'dict/bn.txt', 'emoji/emoji.bin',
                     'emoji/emoji.txt', 'emoji/suggest.txt'):
            require(apk.getinfo('assets/' + item).file_size > 0, item)
        require(apk.getinfo('assets/emoji/emoji.bin').compress_type == 0, 'emoji mmap')
        for index in range(12):
            name = f'assets/loops/{index}.gif'
            data = apk.read(name)
            require(data[:6] == b'GIF89a' and data[-1:] == b';' and
                    struct.unpack_from('<HH', data, 6) == (240, 160) and
                    b'NETSCAPE2.0' in data and data.count(b'\x21\xf9\x04') >= 18, name)
        for index, route in [('voice', b'hi-mr-ur'), ('translate', b'hi-en')]:
            require(any(line.startswith(route + b'\t') for line in
                        apk.read(f'assets/{index}/models.txt').splitlines()), index)
        dex = b''.join(apk.read(n) for n in names if re.fullmatch(r'classes\d*\.dex', n))
        require(b'OneKeyService;' in dex, 'IME service')
        arch = {'arm64-v8a': 183, 'armeabi-v7a': 40, 'x86_64': 62}
        for abi in arch:
            libs = ['onekey', 'onekey_grammar']
            if abi != 'armeabi-v7a':
                libs.append('onekey_voice')
            if abi == 'arm64-v8a':
                libs.extend(['onekey_translate', 'c++_shared'])
            for lib in libs:
                require('lib/' + abi + '/lib' + lib + '.so' in names, abi + '/' + lib)
        for name in sorted(n for n in names if n.endswith('.so')):
            blob = apk.read(name)
            elf(name, blob, arch[name.split('/')[1]])
            if '/libonekey' in name:
                require(b'Java_com_onewave_' in blob or b'JNI_OnLoad' in blob, name + ' JNI')
        print('APK payload verified:', len(names), 'entries,', len(arch), 'ABIs')


if __name__ == '__main__':
    verify(sys.argv[1])
