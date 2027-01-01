"""Validate the actual self-contained Forge release archive, including nested YACL."""
import hashlib
import io
import json
from pathlib import Path
import tomllib
import zipfile

root = Path(__file__).resolve().parents[1]
properties = dict(line.split('=', 1) for line in (root / 'gradle.properties').read_text(encoding='utf-8').splitlines()
                  if '=' in line and not line.startswith('#'))
version = properties['yacl_version']
artifact = root / f"build/libs/rss-automessage-forge-{properties['mod_version']}.jar"
dependency = root / '.gradle-agent/yacl-repository/dev/svyaton/yacl-reforged' / version / f'yacl-reforged-{version}.jar'
source_dir = root / '.gradle-agent/yacl-source' / version.split('+', 1)[1]
assert properties['minecraft_version'] == '26.4' and properties['forge_version'] == '67.0.8'
assert properties['minecraft_version_range'] == '[26.4],[26.4.1]'
provenance = json.loads(dependency.with_name('provenance.json').read_text(encoding='utf-8'))
assert provenance['modified'] and provenance['version'] == version
assert provenance['corresponding_source'] == 'ported-sources.zip'
for file, key in [
    (source_dir / 'upstream.zip', 'source_archive_sha256'),
    (source_dir / 'ported-sources.zip', 'corresponding_source_sha256'),
    (dependency.with_name(f'yacl-reforged-{version}-sources.jar'), 'sources_sha256'),
    (dependency, 'binary_sha256'),
]:
    assert hashlib.sha256(file.read_bytes()).hexdigest() == provenance[key], file
with zipfile.ZipFile(source_dir / 'ported-sources.zip') as sources:
    assert sources.testzip() is None
    prefix = 'yacl-reforged-26.4/'
    for name in ['LICENSE', 'build.gradle.kts', 'gradle/wrapper/gradle-wrapper.jar',
                 'versions/26.4-forge/gradle.properties', 'src/main/java/dev/isxander/yacl3/api/YetAnotherConfigLib.java']:
        assert prefix + name in sources.namelist(), name
    changes = sources.read(prefix + 'src/legal/MODIFICATIONS.md')
    assert version.encode() in changes and provenance['source_commit'].encode() in changes
with zipfile.ZipFile(artifact) as jar:
    assert jar.testzip() is None
    names = jar.namelist()
    assert not any('ForgeSmoke' in name or 'icon720-450' in name for name in names)
    metadata = json.loads(jar.read('META-INF/jarjar/metadata.json'))
    entries = metadata['jars']
    assert len(entries) == 2, 'Expect embedded YACL and the Forge-provided MixinExtras requirement'
    entry = next(item for item in entries if item['identifier']['artifact'] == 'yacl-reforged')
    assert entry['identifier'] == {'group': 'dev.svyaton', 'artifact': 'yacl-reforged'}
    assert entry['version']['artifactVersion'] == version
    assert entry['version']['range'] == f'[{version}]'
    assert entry['path'].startswith('META-INF/jarjar/')
    mixinextras = next(item for item in entries if item['identifier']['artifact'] == 'mixinextras-forge')
    assert mixinextras['identifier']['group'] == 'io.github.llamalad7'
    assert mixinextras['version']['range'] == f"[{properties['mixinextras_version']},)"
    assert len([name for name in names if name.endswith('.jar')]) == 1
    nested = jar.read(entry['path'])
    assert hashlib.sha256(nested).digest() == hashlib.sha256(dependency.read_bytes()).digest(), 'Embedded YACL must be the unchanged verified build'
    mods = tomllib.loads(jar.read('META-INF/mods.toml').decode('utf-8'))
    required = {item['modId']: item for item in mods['dependencies']['rss_automessage']}
    assert required['minecraft']['versionRange'] == properties['minecraft_version_range']
    assert required['forge']['versionRange'] == f"[{properties['forge_version']},)"
    assert required['yacl_reforged']['versionRange'] == f'[{version}]'
    assert 'META-INF/THIRD-PARTY-NOTICES.md' in names
    with zipfile.ZipFile(io.BytesIO(nested)) as yacl:
        assert yacl.testzip() is None
        manifest = tomllib.loads(yacl.read('META-INF/mods.toml').decode('utf-8'))
        mod = manifest['mods'][0]
        assert mod['modId'] == 'yacl_reforged' and mod['version'] == version
        assert manifest['loaderVersion'] == mods['loaderVersion'] == f"[{properties['loader_version']},)"
        nested_deps = {item['modId']: item for item in manifest['dependencies']['yacl_reforged']}
        for name in ('minecraft', 'forge'):
            assert required[name]['mandatory'] and nested_deps[name]['mandatory']
            assert nested_deps[name]['versionRange'] == required[name]['versionRange']
        assert yacl.read('META-INF/MODIFICATIONS.md') == changes
        for mod_jar in (jar, yacl):
            pack = json.loads(mod_jar.read('pack.mcmeta'))['pack']
            assert pack['min_format'] == pack['max_format'] == 104
        assert 'dev/isxander/yacl3/api/YetAnotherConfigLib.class' in yacl.namelist()
        for notice in ['LICENSE', 'NOTICE', 'MODIFICATIONS.md', 'THIRD-PARTY-LICENSES.md']:
            assert f'META-INF/{notice}' in yacl.namelist(), notice
        children = json.loads(yacl.read('META-INF/jarjar/metadata.json'))['jars']
        assert len(children) == 9
        for child in children:
            with zipfile.ZipFile(io.BytesIO(yacl.read(child['path']))) as library:
                assert library.testzip() is None
print(f"PASS: self-contained Forge {properties['minecraft_version_range']} archive; exact YACL + 9 original libraries; licenses retained; {artifact.stat().st_size} bytes")
