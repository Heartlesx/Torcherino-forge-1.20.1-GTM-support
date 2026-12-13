"""Directed build checks against the archived 7.6-gt1 build."""
from pathlib import Path
from zipfile import ZipFile
from hashlib import md5, sha256
from subprocess import check_output
import difflib, json, os, re, sys

old = Path('../dist/Torcherino-1.12.2-7.6-gt1-gtce-no-extra-eu-GT特供.jar')
new = Path(sys.argv[1])
if sha256(old.read_bytes()).hexdigest() != '4df1579321a81576874475a47c270ebba8cc1efedd129ecd36e5dfbaacebdb6f':
    sys.exit('Wrong baseline')
with ZipFile(old) as a, ZipFile(new) as b:
    files = {n for n in a.namelist() if not n.endswith('/')}
    actual = [n for n in b.namelist() if not n.endswith('/')]
    additions = set()
    for cls in ("Targets Selector DirectedContent DirectedContent$1 blocks/blocks/DirectedTorch "
                "blocks/tiles/TileDirectedTorcherino blocks/tiles/TileDirectedTorcherino$1 "
                "blocks/tiles/TileDirectedTorcherino$Compressed blocks/tiles/TileDirectedTorcherino$DoubleCompressed "
                "network/DirectedAction network/DirectedAction$Handler network/TargetPart network/TargetPart$Handler "
                "client/DirectedRenderer client/DirectedTorchScreen client/TargetListScreen client/TargetListScreen$1").split():
        additions.add('com/sci/torcherino/' + cls + '.class')
    root = 'assets/torcherino/'
    keys = {'key.torcherino.batch', 'item.torcherino.selector.name'}
    keys.update('directed.torcherino.' + k for k in (
        'limits torch_hint unbound stats hint1 hint2 hint3 confirm linked wrong sent dimension far invalid '
        'remove_n add_n limit edge unloaded empty manage info range search remove clear sure').split())
    for prefix in ['', 'compressed_', 'double_compressed_']:
        name = prefix + 'directed_torcherino'
        keys.add('tile.torcherino.' + name + '.name')
        for pattern in ('blockstates/{}.json', 'models/block/{}.json', 'models/block/{}_wall.json',
                        'models/item/{}.json', 'textures/blocks/{}.png'):
            additions.add(root + pattern.format(name))
        variants = json.loads(b.read(root + 'blockstates/' + name + '.json'))['variants']
        for face in ('up', 'east', 'south', 'west', 'north'):
            suffix = '' if face == 'up' else '_wall'
            if variants['facing=' + face]['model'] != 'torcherino:' + name + suffix:
                sys.exit('Bad torch model: ' + name)
    additions.update([root + 'textures/items/selector.png', root + 'models/item/selector.json'])
    if sorted(files | additions) != sorted(actual):
        sys.exit('Entry mismatch: ' + str((files | additions).symmetric_difference(actual)))
    for n in actual:
        if n.endswith('.class'):
            if b.read(n)[6:8] != b'\x00\x34':
                sys.exit('Not Java 8: ' + n)
        elif n.endswith('.lang'):
            original = a.read(n).decode('utf8').splitlines()
            current = b.read(n).decode('utf8').splitlines()
            extra = current[len(original):]
            if current[:len(original)] != original or len(extra) != len(keys) or {line.split('=')[0] for line in extra} != keys:
                sys.exit('Language mismatch: ' + n)
        elif n in additions:
            if n.endswith('.json'):
                json.loads(b.read(n))
            elif b.read(n)[16:24] != bytes.fromhex('0000001000000010'):
                sys.exit('Expected 16x16 texture: ' + n)
        elif n not in ('mcmod.info', 'META-INF/MANIFEST.MF') and md5(a.read(n)).digest() != md5(b.read(n)).digest():
            sys.exit('Resource mismatch: ' + n)
    info = json.loads(b.read('mcmod.info'))[0]
    if info['version'] != '8.0.0' or 'Extra_RawStyle' not in info['authorList']:
        sys.exit('Invalid metadata')
    print('Entry checks OK:', len(actual), 'files,', len(keys), 'new keys per language')

classes = sorted(n[:-6].replace('/', '.') for n in files if n.endswith('.class'))
def dump(jar, *options):
    return check_output([Path(os.environ['JAVA_HOME']) / 'bin/javap.exe', '-J-Dfile.encoding=UTF-8', '-classpath', jar, *options, *classes]).decode('utf8').replace('\r\n', '\n')

for label, jar in [('old', old), ('new', new)]:
    Path('build/' + label + '.api').write_text(dump(jar, '-protected', '-s'), encoding='utf8')
# Exclude only the new proxy entry points and client key binding.
api = Path('build/new.api').read_text(encoding='utf8')
api = re.sub(r'  public (?:void (?:select|openDirected|receive)\([^)]*\)|static net.minecraft.client.settings.KeyBinding batch);\n    descriptor: [^\n]+\n\n?', '', api)
if Path('build/old.api').read_text(encoding='utf8') != api:
    sys.exit('Public/protected API changed')
print('API matched:', len(classes))

def instructions(jar):
    text = dump(jar, '-p', '-c')
    text = re.sub(r'#\d+(?:,\s+\d+)?\s+//', '//', text)
    text = re.sub(r'(?m)^\s*\d+: +', '', text)
    text = re.sub(r'((?:if\w+|goto) +)\d+', r'\1', text)
    return [re.sub(' +',' ',line.replace('ldc_w ', 'ldc ')) for line in text.splitlines() if line.strip()]

# These six integration points intentionally reference new classes.
changed = {'CommonProxy', 'ClientProxy', 'RangeHooks', 'network.EventHandler', 'client.RangeClientHooks', 'client.RangeClient'}
classes = [c for c in classes if c.replace('com.sci.torcherino.', '') not in changed]
before, after = instructions(old), instructions(new)
diff = list(difflib.unified_diff(before, after, n=1, lineterm=''))
Path('build/instructions.diff').write_text('\n'.join(diff), encoding='utf8')

# Compare resolved constants and calls, ignoring javac's redundant type checks.
def symbols(lines):
    return [line.split('// ', 1)[1] for line in lines if '// ' in line
            and not line.startswith('checkcast ') and 'java/lang/Class.asSubclass:' not in line
            and line != 'ldc // class net/minecraft/tileentity/TileEntity']
if symbols(before) != symbols(after):
    sys.exit('Changed symbols: see build/instructions.diff')
print('Symbol and literal sequence matched')
