#!/usr/bin/env python3
"""Verify every HTTP route pattern in FCHAT_API.md appears in FeatureCatalog.kt.

Run from the project root: python tools/check_api_coverage.py
The GET /api/ws index row is intentionally excluded because it is a WebSocket
handshake handled by FChatNetwork.openRealtime(), not a REST request.
"""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
DOC = ROOT.parent / "FCHAT_API.md"
CATALOG = ROOT / "app/src/main/java/com/fchat/mobile/data/FeatureCatalog.kt"

if not DOC.exists():
    raise SystemExit(f"Missing API documentation: {DOC}")

text = DOC.read_text(encoding="utf-8")
start = text.find("## 19. Complete endpoint index")
end = text.find("## 20. Android implementation notes", start)
if start < 0 or end < 0:
    raise SystemExit("Could not find endpoint index section in FCHAT_API.md")
index = text[start:end]

def norm(method: str, path: str) -> tuple[str, str]:
    return method, path.split("?", 1)[0]

backend = {
    norm(method, path)
    for method, path in re.findall(
        r"^\| (GET|POST|PUT|PATCH|DELETE) \| `([^`]+)` \|", index, re.MULTILINE
    )
    if path != "/api/ws"
}
source = CATALOG.read_text(encoding="utf-8")
client = {
    norm(method, path)
    for method, path in re.findall(
        r'ApiEndpoint\("(GET|POST|PUT|PATCH|DELETE)", "([^"]+)"\)', source
    )
}
missing = sorted(backend - client)
print(f"Backend HTTP route patterns: {len(backend)}")
print(f"Client route patterns:        {len(client)}")
print(f"Missing route patterns:       {len(missing)}")
if missing:
    for method, path in missing:
        print(f"  {method:6} {path}")
    sys.exit(1)
print("PASS: every indexed HTTP route pattern is represented in FeatureCatalog.kt.")
