#!/bin/sh
# 언어별 앱 이름과 권한 설명을 번역 파일에서 뽑고 Xcode 프로젝트를 만든다. 필요한 것: python3, xcodegen
set -e
cd "$(dirname "$0")"
python3 - <<'PY'
import pathlib
WHY = "펫에게 보여 줄 사진을 찍을 때만 카메라를 써요."
TAGS = {"zh-CN": "zh-Hans", "zh-TW": "zh-Hant"}
out = pathlib.Path("build/res"); out.mkdir(parents=True, exist_ok=True)
def put(tag, name, why):
    d = out / (TAGS.get(tag, tag) + ".lproj"); d.mkdir(exist_ok=True)
    (d / "InfoPlist.strings").write_text(f'"CFBundleDisplayName" = "{name}";\n"NSCameraUsageDescription" = "{why}";\n')
put("ko", "몽글", WHY)
for f in sorted(pathlib.Path("../app/src/main/resources/lang").glob("*.tsv")):
    words = dict(l.split("\t", 1) for l in f.read_text().splitlines() if "\t" in l)
    put(f.stem, "Mongle", words[WHY].replace('"', '\\"'))
PY
xcodegen generate --quiet
