"""Extract a release section from CHANGELOG.md for gh release create."""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def main():
    tag = sys.argv[1] if len(sys.argv) > 1 else ''
    version = tag[1:] if tag.startswith('v') else tag
    text = (ROOT / 'CHANGELOG.md').read_text(encoding='utf-8')
    pattern = re.compile(r'^## ' + re.escape(version) + r'.*?$(.*?)(?=^## |\Z)', re.M | re.S)
    match = pattern.search(text)
    if match:
        print(match.group(1).strip())
    else:
        print(f'weiwei prerelease {version}')


if __name__ == '__main__':
    main()
