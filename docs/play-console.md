# Play Console에 넣을 답

2026-12-29에 확인한 기준이다. 콘솔의 질문 문구는 바뀔 수 있으니 뜻을 보고 고른다. 영어로 적은 칸은 심사자가 읽는 칸이라 그대로 붙여 넣는다.

## 앱 만들기와 스토어 설정

| 항목 | 값 |
| --- | --- |
| 기본 언어 | 한국어(ko-KR). 나머지 언어는 번역 추가 |
| 앱 또는 게임 | 게임 |
| 카테고리 | 시뮬레이션 |
| 무료 또는 유료 | 무료. 한 번 무료로 내면 유료로 바꿀 수 없고, OpenAI 이용 조건 때문에도 무료여야 한다 |
| 패키지 이름 | com.kokomasoft.mongle |
| 연락처 | 이메일 필수 (직접 입력) |
| 개인정보처리방침 | https://github.com/kueen108/Mongle/blob/main/PRIVACY.md (저장소가 공개여야 열린다) |

언어별 제목, 짧은 설명, 자세한 설명, 출시 노트는 `fastlane/metadata/android/<언어>/`에 있다. "다마고치"는 다른 회사의 상표라 제목과 설명에 쓰지 않았다.

## 앱 콘텐츠

- **광고**: 없음
- **앱 액세스**: 모든 기능을 로그인 없이 쓸 수 있다고 답하지 말고, 일부 기능이 제한된다고 고른 뒤 아래를 붙인다.

> All core features (raising the pet, mini games, trips, dressing up, offline chat, home screen walk) work without signing in. Optional: AI chat with the user's own account. Open Settings (gear, top right) and either tap "Continue with ChatGPT" (requires the user's own ChatGPT Plus or Pro plan) or paste an Anthropic API key. The app has no account system of its own.

심사자가 AI 대화를 직접 보려면 시험용 Claude API 키를 이 칸에만 적어 준다. 심사가 끝나면 그 키를 지운다.

- **타겟층**: 13세 미만은 고르지 않는다. ChatGPT 연결이 만 14세 이상이므로 16~17세와 18세 이상을 권한다. 그림이 귀여워 "아동의 관심을 끌 수 있는가"를 물으면 그렇다고 답하고, 아동을 대상으로 만들지 않았다고 적는다.
- **콘텐츠 등급**: 카테고리는 게임. 만화풍 폭력(펫 던지기)과 거친 유머(응가)는 예. 사실적인 폭력, 공포, 성적 내용, 욕설, 약물, 도박은 모두 없음. 사용자끼리의 소통 없음. 위치 공유 없음. 디지털 구매 없음. 생성형 AI로 만든 글이 나오는지 물으면 그렇다고 답한다.
- **뉴스 앱, 정부 앱, 금융 기능, 건강 기능**: 모두 아니요
- **광고 ID**: 쓰지 않음

## 데이터 보안

전제: 신고 주소(`mongle.reportUrl`)를 채운 빌드 기준이다.

| 질문 | 답 |
| --- | --- |
| 데이터를 수집하거나 공유하나요 | 예 |
| 전송 중 암호화하나요 | 예 (HTTPS만 사용) |
| 계정을 만들 수 있나요 | 아니요 |
| 삭제를 요청할 방법이 있나요 | 예. 대화, 기억, 키는 앱 설정에서 지우고, 신고 내용은 90일 뒤 지워지며 문의 이메일로 먼저 지워 달라고 할 수 있다 |

| 데이터 유형 | 수집 | 공유 | 필수 여부 | 목적 | 이유 |
| --- | --- | --- | --- | --- | --- |
| 메시지: 기타 인앱 메시지 | 예 | 아니요 | 선택 | 앱 기능 | AI를 연결한 사용자의 대화가 OpenAI 또는 Anthropic으로 간다 |
| 앱 활동: 기타 사용자 제작 콘텐츠 | 예 | 아니요 | 선택 | 앱 기능 | 펫이 기억하는 사실, 일기, 신고한 글, 사용자가 그린 그림(1.6부터) |
| 사진 및 동영상: 사진 | 예 | 아니요 | 선택 | 앱 기능 | 1.6부터. AI를 연결한 사용자가 펫에게 보여 준 사진 한 장이 OpenAI 또는 Anthropic으로 간다. 앱은 저장하지 않는다 |
| 개인 정보: 이름 | 예 | 아니요 | 선택 | 앱 기능, 맞춤설정 | 사용자가 펫에게 알려 준 이름이 대화와 함께 간다 |

- 공유를 "아니요"로 고른 근거: Google은 사용자가 스스로 시작했고 전송을 예상할 수 있거나, 눈에 띄는 안내와 동의를 거친 전송을 공유로 보지 않는다. 앱은 연결하기 전에 무엇이 어디로 가는지 알리고 동의를 받는다. 보수적으로 답하고 싶으면 위 네 줄의 공유도 "예"로 고른다.
- 이메일과 계정 식별 값은 OpenAI가 로그인할 때 앱에 주고 기기에만 남으므로 수집으로 적지 않는다.
- 1.6은 새 권한을 요청하지 않는다. 사진은 시스템 사진 선택기와 카메라 앱이 넘겨주는 한 장만 받으므로 `CAMERA`, `READ_MEDIA_IMAGES`가 없고, "사진 및 동영상 권한" 신고도 해당하지 않는다. 기울기와 접힘 센서 값은 기기 안에서만 쓴다.
- 1.7은 `RECORD_AUDIO`를 새로 요청한다. 펫에게 노래를 가르칠 때만 쓰고, 소리를 기기 안에서 음높이로 바꾼 뒤 버린다. 저장하거나 보내지 않으므로 "오디오"는 수집으로 신고하지 않는다. 펫이 그린 그림과 그 바탕이 된 사진도 기기를 떠나지 않는다.
- 1.9는 새 권한을 요청하지 않고 새로 보내거나 저장하는 정보도 없으므로 데이터 보안 답은 1.8과 같다.
- 1.8은 새 권한을 요청하지 않는다. 미래로 보내는 편지와 첫마디는 기기에만 저장하고 보내지 않으므로 데이터 보안 답은 1.7과 같다.
- 1.8을 올리기 전에 편지를 적은 `PRIVACY.md`가 main에 먼저 올라가 있어야 한다.
- 1.7을 올리기 전에 마이크를 적은 `PRIVACY.md`가 main에 먼저 올라가 있어야 한다.
- 1.6을 올리기 전에 콘솔의 데이터 보안에 사진 줄을 더하고, `PRIVACY.md`가 main에 먼저 올라가 있어야 한다.
- 정의: https://support.google.com/googleplay/android-developer/answer/10787469

## 포그라운드 서비스 (specialUse)

시연 영상은 실제 휴대폰에서 찍은 화면이어야 심사에서 가장 확실하다. 폰 화면 녹화로 "마실을 누름, 홈 화면에 나온 펫을 쓰다듬고 던짐, 알림에서 들어오게 함"을 30초쯤 찍어 YouTube에 일부 공개로 올리고 그 주소를 넣는다. `몽글-심사용-마실-시연.mp4`는 앱의 그림 코드를 예시 홈 화면 위에 그린 영상이라 촬영 순서를 정할 때 참고로 쓴다.

- 용도를 고르는 목록에 맞는 것이 없으므로 기타를 고르고 아래를 적는다.

> The user taps "Go out" and sends their virtual pet out of the app. The service keeps the pet drawn on top of the home screen, where the user can toss it, draw toys for it and talk to it. It runs only after this tap, shows a notification the whole time, and stops when the user taps "Send home" in the notification, sends the pet home from its menu, or opens the app.

- 미뤄지거나 끊기면 사용자가 겪는 일:

> The pet is a visible, interactive object the user is playing with. If the task is deferred, nothing appears after the tap. If it is interrupted, the pet disappears from the screen in the middle of play.

- 다른 유형이 맞지 않는 이유를 물으면:

> No other foreground service type covers an interactive overlay character. The service uses no location, camera, microphone, media playback or data sync.

`shortService`는 ChatGPT 로그인 창을 여는 동안만 쓰고 따로 신고할 내용이 없다.

## 다른 앱 위에 표시 (SYSTEM_ALERT_WINDOW)

묻는 칸이 나오면 아래를 붙인다.

> Used only to draw the user's virtual pet on the home screen after the user sends it out. The permission is requested in context, right after an in-app explanation. The app does not read other apps' content, does not cover system dialogs, does not show ads, and does not use Accessibility.

## AI로 만든 콘텐츠

- 대화 답변과 일기에는 앱 안 신고 버튼(깃발)이 있다. Google Play는 AI 앱에 [앱 안 신고 기능](https://support.google.com/googleplay/android-developer/answer/13985936)을 요구하므로 `mongle.reportUrl`을 채운 빌드로 올린다.
- 스토어 이미지를 AI로 만들었는지 묻는 칸에는 그렇다고 답한다. 그림은 AI가 쓴 코드로 그렸다.

## 테스트

2023년 11월 13일 뒤에 만든 개인 개발자 계정은 [비공개 테스트](https://support.google.com/googleplay/android-developer/answer/14151465)에 테스터 12명 이상이 14일 연속 참여해야 프로덕션을 신청할 수 있다. 조직 계정은 해당하지 않는다.

순서: 내부 테스트에 AAB 올리기 → 비공개 테스트 트랙 열고 테스터 초대 → 14일 뒤 대시보드에서 프로덕션 신청.

프로덕션 신청 때 쓸 답:

> **About the app**: Mongle is a casual virtual pet for people who want a gentle companion without pressure. The pet never dies and there are no ads or purchases. What stands out is that the pet leaves the app and plays on the home screen, and that users may bring their own AI account for richer conversations.

비공개 테스트에 대한 답(받은 의견과 고친 점)은 실제 결과로 적어야 하므로 비워 두었다.

## 그래픽

[Google 기준](https://support.google.com/googleplay/android-developer/answer/9866151)에 맞췄다.

| 파일 | 규격 | 올리는 곳 |
| --- | --- | --- |
| icon-512.png | 512×512, 32비트 PNG | 앱 아이콘 |
| feature-1024x500.png | 1024×500, 24비트 PNG | 그래픽 이미지 |
| phone-1~8.png | 1080×1920, 9:16 | 휴대전화 스크린샷 |
| tablet-1~4.png | 1440×2560, 9:16 | 7인치와 10인치 태블릿 스크린샷에 같은 파일 |
