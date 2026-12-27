import re
import sys
from pathlib import Path

version = sys.argv[1].lstrip("v")
for name in ("README.md", "docs/index.html"):
    p = Path(name)
    if not p.exists():
        continue
    s = p.read_text()
    s = re.sub(r'(Version:\s*<code>)\d+\.\d+\.\d+(</code>)', rf'\g<1>{version}\g<2>', s)
    s = re.sub(r'(app\.revera\.aa\s+)\d+\.\d+\.\d+(\s+arm64)', rf'\g<1>{version}\g<2>', s)
    s = re.sub(r'("softwareVersion"\s*:\s*")\d+\.\d+\.\d+(")', rf'\g<1>{version}\g<2>', s)
    s = re.sub(r'((?:IMA|Revera(?:-AA)?)\s+v?)\d+\.\d+\.\d+', rf'\g<1>{version}', s)
    s = re.sub(r'(Version\s*:?\s*v?)\d+\.\d+\.\d+', rf'\g<1>{version}', s)
    s = re.sub(
        r'(releases/)(?:latest/download|download/v\d+\.\d+\.\d+)(/IMA-)(?:\d+\.\d+\.\d+-)?((?:ARMv8|ARMv7|universal|TV)\.apk)',
        rf'\g<1>download/v{version}\g<2>{version}-\g<3>',
        s,
    )
    s = re.sub(
        r'(<code>IMA-)(?:\d+\.\d+\.\d+-)?((?:ARMv8|ARMv7|universal|TV)\.apk</code>)',
        rf'\g<1>{version}-\g<2>',
        s,
    )
    p.write_text(s)
