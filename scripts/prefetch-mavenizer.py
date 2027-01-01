"""Warm the Mavenizer 0.5.14 cache in CI. Its HTTP client times out after 5 s."""
from concurrent.futures import ThreadPoolExecutor
from hashlib import sha256
from pathlib import Path
from time import sleep
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / ".gradle-agent"
CACHE = HOME / "caches/minecraftforge/forgegradle/mavenizer/caches/maven"
FORGE = "https://maven.minecraftforge.net/"
CENTRAL = "https://repo.maven.apache.org/maven2/"


def destinations(path):
    # Both MCP and Forge use the same merge tool from separate caches.
    if path.startswith("net/minecraftforge/minecraft-mavenizer/"):
        return [HOME / "ci-tools" / Path(path).name]
    if path.startswith(("net/minecraftforge/installertools/", "org/vineflower/")):
        return [CACHE / "mcp-tools" / path]
    if path.startswith("net/minecraftforge/mergetool/"):
        return [CACHE / repo / path for repo in ("mcp-tools", "forge")]
    return [CACHE / "forge" / path]


def fetch(line):
    expected, path = line.split()
    targets = destinations(path)
    if all(f.is_file() and sha256(f.read_bytes()).hexdigest() == expected for f in targets):
        return
    if path.startswith(("net/minecraftforge/", "de/oceanlabs/", "org/spongepowered/")):
        repos = [FORGE, FORGE + "releases/"]
    else:
        repos = [CENTRAL, FORGE]
    for attempt in range(4):
        try:
            url = repos[attempt % 2] + path
            request = Request(url, headers={"User-Agent": "Gradle/9.7.1"})
            with urlopen(request, timeout=75) as response:
                data = response.read()
            break
        except OSError as error:
            print(f"Download failed for {url}: {error}", flush=True)
            if attempt == 3:
                raise
            sleep(2 ** attempt)
    if sha256(data).hexdigest() != expected:
        raise ValueError(f"Unexpected SHA-256 for {path}")
    for target in targets:
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(data)
    print(f"Verified {path}", flush=True)


if __name__ == "__main__":
    pins = Path(__file__).with_name("mavenizer-26.4.sha256").read_text().splitlines()
    with ThreadPoolExecutor(max_workers=4) as workers:
        list(workers.map(fetch, pins))
    print(f"Verified {len(pins)} Mavenizer artifacts")
