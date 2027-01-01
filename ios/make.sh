#!/bin/sh
# 언어별 앱 이름과 권한 설명을 번역 파일에서 뽑고 Xcode 프로젝트를 만든다. 필요한 것: python3, xcodegen
set -e
cd "$(dirname "$0")"
python3 - <<'PY'
import pathlib
WHY = "펫에게 보여 줄 사진을 찍을 때만 카메라를 써요."
MIC = "펫에게 노래를 가르칠 때만 마이크를 써요. 소리는 이 기기 안에서만 듣고 저장하지 않아요."
TAGS = {"zh-CN": "zh-Hans", "zh-TW": "zh-Hant"}
out = pathlib.Path("build/res"); out.mkdir(parents=True, exist_ok=True)
def put(tag, name, why, mic):
    d = out / (TAGS.get(tag, tag) + ".lproj"); d.mkdir(exist_ok=True)
    (d / "InfoPlist.strings").write_text(f'"CFBundleDisplayName" = "{name}";\n"NSCameraUsageDescription" = "{why}";\n"NSMicrophoneUsageDescription" = "{mic}";\n')
put("ko", "몽글", WHY, MIC)
for f in sorted(pathlib.Path("../app/src/main/resources/lang").glob("*.tsv")):
    words = dict(l.split("\t", 1) for l in f.read_text().splitlines() if "\t" in l)
    put(f.stem, "Mongle", *(words[k].replace('"', '\\"') for k in (WHY, MIC)))
PY
xcodegen generate --quiet
