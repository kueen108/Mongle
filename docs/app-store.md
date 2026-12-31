# App Store Connect에 넣을 답

2026-12-31에 정리했다. 질문 문구는 바뀔 수 있으니 뜻을 보고 고른다. 영어로 적은 칸은 심사자가 읽는 칸이라 그대로 붙여 넣는다.

## 앱 정보

| 항목 | 값 |
| --- | --- |
| 번들 ID | com.kokomasoft.mongle (위젯은 com.kokomasoft.mongle.widget) |
| App Group | group.com.kokomasoft.mongle |
| 기본 언어 | 영어(미국). 스크린샷을 올리지 않은 언어에는 기본 언어의 것이 보인다 |
| 카테고리 | 게임 > 시뮬레이션 |
| 가격 | 무료. OpenAI 이용 조건 때문에도 무료여야 한다 |
| 개인정보처리방침 | https://github.com/kueen108/Mongle/blob/main/PRIVACY.md |
| 지원 URL | https://github.com/kueen108/Mongle |
| 배포 지역 | 중국 본토와 베트남을 뺀 173곳. 중국 본토는 새 AI 앱에 AI 생성 콘텐츠(AIGC) 서비스 신고와 보안 평가를, 베트남은 게임 허가를 요구한다 |
| Mac, Vision Pro | 시험하지 않아서 꺼 두었다 |
| 암호화 | 면제 대상만 사용(HTTPS와 시스템 암호화). Info.plist에 적어 두었다 |
| 라이선스 | GPL-3.0에 `LICENSE-EXCEPTION.md`의 App Store 배포 허용을 더한 것 |

언어별 이름, 부제, 검색어, 소개 글은 `fastlane/metadata/ios/<언어>/`에 있다. Play 글에서 마실과 위젯을 iPhone에 맞게 바꾸고 Android 권한 설명을 뺐다. "다마고치"는 다른 회사의 상표라 쓰지 않는다.

## 앱이 수집하는 개인정보

추적은 없음. AI를 연결한 사용자의 내용이 그 사용자의 OpenAI 또는 Anthropic 계정으로 가므로 "사용자와 연결됨"으로 답한다. `ios/App/PrivacyInfo.xcprivacy`와 같아야 한다.

| 데이터 유형 | 목적 | 이유 |
| --- | --- | --- |
| 기타 사용자 콘텐츠 | 앱 기능 | 대화, 기억, 일기, 그림, 신고한 글 |
| 사진 또는 비디오 | 앱 기능 | AI를 연결한 사용자가 펫에게 보여 준 사진 한 장 |
| 이름 | 앱 기능 | 펫에게 알려 준 이름이 대화와 함께 간다 |

이메일과 계정 식별 값은 OpenAI가 로그인할 때 앱에 주고 기기에만 남으므로 적지 않는다.

## 연령 등급

만화 폭력(펫 던지기)과 저속한 유머(응가)는 가끔 있음. 사실적인 폭력, 공포, 성적 내용, 욕설, 약물, 도박, 사용자끼리의 소통, 광고, 구매는 모두 없음. AI가 글을 만드는지 물으면 그렇다고 답한다. ChatGPT 연결이 만 14세 이상이라 Play와 같이 16세 이상을 권한다. 어린이 카테고리는 고르지 않는다.

## 심사 메모

> Mongle is a virtual pet game. All core features (raising the pet, mini games, drawing, trips, dressing up, offline chat, the yard, widgets and the Live Activity) work without signing in. The app has no account system of its own, no ads and no purchases.
>
> Optional AI chat uses the user's own account. Open Settings (gear, top right) and either tap "Continue with ChatGPT" (requires the user's own ChatGPT Plus or Pro plan) or paste an Anthropic API key. Before anything is sent, the app names the company and lists what is sent, and the user must agree. AI replies can be reported with the flag in the chat history and the diary.
>
> Live Activity: tap "Go out" at the right side of the room, then go to the Home Screen. The pet appears in the Dynamic Island and on the Lock Screen, where it can be stroked or sent home.

심사자가 AI 대화를 직접 보려면 시험용 Claude API 키가 필요하다. 키는 Charlie가 심사 메모에 직접 적고, 심사가 끝나면 지운다.
