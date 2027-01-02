# 몽글

> **Mongle** is a free, open-source AI virtual pet for Android, iPhone and iPad, written in Kotlin and Compose. Everything on screen is drawn in code. Players may connect their own ChatGPT plan (Sign in with ChatGPT) or a Claude API key; it also works fully offline. There is no server, no ads and no payment. Licensed under GPL-3.0.

말랑한 2D 펫을 키우는 AI 펫 앱. Android, iPhone, iPad에서 돈다. Kotlin과 Compose로 만들었고, 캐릭터와 방, 아이콘까지 이미지 파일 없이 전부 `Canvas` 코드로 그린다(앱 아이콘 PNG만 예외이며 같은 코드로 뽑았다).

## 실행

Android Studio로 열거나 `./gradlew installRelease`. 폰에서는 debug보다 release 빌드가 훨씬 부드럽다. minSdk 26.

## 구조

| 패키지 | 하는 일 |
| --- | --- |
| `core` | 게임 규칙. 자라기는 `Forms.kt`, 여행은 `Travel.kt`, 할 일과 질문은 `Daily.kt`, 대화 기억은 `Bond.kt`, 크레용 그림 알아보기는 `Doodles.kt`, 살아난 그림의 몸은 `Sketch.kt`, 꿈은 `Dream.kt`, 콧노래 알아듣기는 `Song.kt`, 사진을 크레용 획으로 바꾸기는 `Painter.kt`, 영화에 넣을 장면 고르기는 `Film.kt`, 미래로 보내는 편지는 `Letter.kt`. `PetState`를 받아 새 `PetState`를 돌려주는 순수 함수라 단위 테스트가 쉽다. 수치 조정은 `PetEngine.kt`와 `Items.kt`에서 |
| `art` | 그림. 캐릭터는 `PetArt.kt`, 자세와 표정 값은 `PetPose.kt` |
| `ui` | 화면과 `GameModel`. 움직임은 `PetAnimator.kt`의 용수철 물리에서 나온다. 홈 화면에서의 움직임은 `Roam.kt`, 그림은 `RoamArt.kt`, 꾹 눌러 여는 바다·커져라·별밤은 `Show.kt`와 `ShowArt.kt`. 방의 깊이와 접힘은 `Depth.kt`, 그림 친구들은 `Playroom.kt`(방)와 `Pal.kt`(마실). 놀이는 `CatchGame` 같은 규칙 클래스와 화면을 한 파일에 두고(`JumpGame.kt`, `MatchGame.kt`, `SeekGame.kt`, `BeatGame.kt`, `ChamGame.kt`, `TowerGame.kt`, `SparkGame.kt`, `MergeGame.kt`, `SledGame.kt`), 시작과 결과 창은 `GameScreen.kt`의 `GameShell`이 맡는다 |
| `ai` | 오프라인 `LocalBrain`과, 연결한 AI로 생각하는 `Thinker`의 두 구현 `ChatGptBrain`, `ClaudeBrain`. 묻는 말과 답 해석은 `PetPrompt.kt` 한곳에 있다 |
| `platform` | 저장, 키 보관, 효과음과 배경 음악 합성, 알림, 위젯(`PetWidget`), 홈 화면 마실(`RoamService`), 공유(`SharePicture`), 센서(`Motion`), 사진 읽기(`Snap`), 마이크와 노래 재생(`Mic`), `MainActivity` |

`core`, `art`, `ui`, `ai`는 Android API를 직접 쓰지 않는다.

## iPhone과 iPad

`ios/`는 따로 도는 Gradle 빌드(Kotlin Multiplatform, Compose Multiplatform)다. `app/`의 `core`, `art`, `ai`, `ui`를 복사하지 않고 그대로 읽어 `MongleKit` 프레임워크로 묶는다. 기기마다 다른 호출은 `port` 패키지에 Android용과 iOS용 파일이 하나씩 있다.

```mermaid
flowchart LR
  shared["app/의 core · art · ai · ui"] --> android["platform (Android)"]
  shared --> kit["ios/src: port · platform"]
  kit --> app["ios/App (Swift)"]
  kit -- "App Group의 glance.json과 그림" --> widget["ios/Widget: 위젯, 라이브 액티비티"]
```

- 실행: `ios/make.sh`를 돌리면 `ios/Mongle.xcodeproj`가 생긴다(xcodegen 필요). 그다음은 Xcode에서 연다. iOS 17부터.
- 테스트: `./gradlew -p ios iosSimulatorArm64Test`. `app/`의 규칙 테스트도 함께 돈다.
- 마실: iOS는 다른 앱 위에 그릴 수 없어 앱 안의 마당(`Yard.kt`)에서 논다. 앱을 나가면 라이브 액티비티가 이어받는다.
- App Store에 넣을 글은 `fastlane/metadata/ios/`, 답은 `docs/app-store.md`에 있다.

## 언어

16개 언어를 지원한다. 코드에는 한국어 원문을 `tr("{0} 먹었다", 이름)`처럼 적고, 번역은 `app/src/main/resources/lang/<태그>.tsv`에 "원문<탭>번역"으로 둔다. `Words.lang`이 고른 언어이고, 고른 적이 없으면 폰의 언어를 따른다. 지원하지 않는 언어의 폰에서는 영어가 나온다.

- 문장을 고치거나 더하면 모든 tsv의 같은 원문 줄도 고친다. 빠진 번역, 어긋난 `{0}`, 남은 한국어는 `WordsTest`가 잡는다.
- `@`로 시작하는 줄은 오프라인 대화가 사용자의 말을 알아듣는 정규식이다(`LocalBrain`).
- 언어를 더하려면 `Lang`에 한 줄, tsv 하나, `res/values-*/strings.xml`, `res/xml/locales_config.xml`, 글꼴(`platform/Tongue.kt`의 `fontFile`)을 더한다. 글꼴은 용량을 줄이려고 필요한 글자만 남긴 것이다.
- AI에게 주는 지시문은 한국어이고, 답할 언어만 끝에 영어로 붙인다(`PetPrompt.tongue`).

## AI

설정에서 아래 중 하나를 연결하면 대화와 일기를 AI가 쓴다. 말과 함께 표정, 몸짓, 기억할 사실을 JSON으로 받아 캐릭터가 그대로 연기한다. 연결이 없으면 `LocalBrain`이 답한다. 연결했는데 실패하면 `LocalBrain`이 대신 답하되, 대화창에 이유와 "다시 묻기"를 보여 준다. 설정의 연결 상태는 로그인 여부가 아니라 마지막 호출의 결과다. 키와 토큰은 Keystore로 암호화해 저장한다.

- **ChatGPT 구독** (`ChatGptAuth`, `ChatGptBrain`): OpenAI의 [Sign in with ChatGPT](https://developers.openai.com/siwc/token-sharing-open-source)로 로그인해 Plus·Pro 플랜 사용량으로 대화한다. OpenAI는 이 방식을 오픈소스와 개인용 로컬 앱에 열어 두었고, [이용 조건](https://openai.com/policies/sign-in-with-chatgpt-terms/)을 지켜야 한다. 유료 앱이나 서버를 두는 앱은 먼저 [신청](https://openai.com/form/sign-in-with-chatgpt-interest/)해야 한다. 공식 devkit은 비상업 라이선스라 코드를 쓰지 않고 공개 규격대로 새로 짰다.
  - 요청은 사용자의 폰에서 OpenAI로 바로 가고, 토큰은 기기에만 있다. 이 구조를 바꾸거나 AI 기능에 돈을 받으면 조건이 달라진다.
  - 사용자가 말을 걸지 않았는데 플랜을 쓰는 일은 연결할 때 받은 동의(`Settings.auto`)가 있을 때만 한다. 새 기능에서도 이 값을 확인한다.
- **Claude API 키** (`ClaudeBrain`): Anthropic은 다른 앱이 Claude 구독 로그인을 제공하는 것을 [허용하지 않는다](https://code.claude.com/docs/en/legal-and-compliance). Max, Ultra, Team 구독자는 매달 나오는 [API 크레딧](https://support.claude.com/en/articles/17154008-monthly-api-credits-for-max-ultra-and-team-plans)을 Console 조직에 연결해 그 조직의 키로 쓸 수 있다.

### 이어지는 대화

- 최근 대화는 그대로 보낸다. 쌓이면 오래된 부분을 AI가 "우리 이야기"로 접고(`Bond.toFold`), 접은 뒤에도 원문 600줄까지는 남겨 두었다가 비슷한 말이 나오면 다시 꺼낸다(`Bond.remindedOf`).
- 답마다 속마음(`thought`), 약속(`plan`), 틀려진 기억(`forget`), 행동(`deed`)을 함께 받는다. 약속한 날이 지나면 펫이 먼저 어땠는지 묻는다.
- "펫이 먼저 말을 걸 때도 AI 쓰기"를 켠 사용자만, 앱을 열면(20분에 한 번까지) 먼저 건넬 말과 혼잣말을 한 번에 받아 두고 하나씩 꺼내 쓴다. 홈 화면에서 할 말에는 보호자 이야기를 넣지 않게 한다.

### 사진과 그림

- 사진은 사용자가 보여 줄 때만, 긴 변을 줄인 JPEG 한 장으로 그 말에만 실어 보낸다. 대화 기록에는 "사진을 보여 줬다"는 글만 남는다. 연결이 없으면 `Tint`로 빛깔만 보고 답한다.
- 그린 친구의 이름과 꿈 이야기에 AI를 쓰는 일은 `Settings.auto`가 켜져 있을 때만 한다. 꺼져 있으면 `LocalBrain`과 `Dreams`가 짓는다.

## 늘어나는 볼, 노래, 펫의 그림

```mermaid
flowchart LR
  hum["콧노래 (Mic)"] --> ear["Ear: 0.01초마다 음높이"] --> write["Songs.write: 음표·박자·조·화음"] --> song["PetState.song"] --> synth["Synth.perform: 목소리·친구들·반주 WAV"]
  photo["사진 한 장"] --> paint["Painter.paint: 굵은 획 → 가는 획 → 윤곽선"] --> art["PetState.drawings"] --> paper["Paper: 한 획씩 그리기, 방 액자"]
```

- 늘어나는 볼은 다 그린 펫을 그물(`port/Mesh.kt`)에 입혀 잡은 자리만 끌어당긴다. 얼마나 끌리고 어떻게 돌아오는지는 `Taffy.kt`에 있다.
- 마이크 소리는 `Ear`가 음높이로 바꾸고 바로 버린다. 파일로 쓰지 않고 음표만 저장한다. 권한은 노래를 처음 가르칠 때 묻는다.
- 펫이 그릴 사진은 AI를 연결했어도 보내지 않는다. 저장하는 것은 획뿐이고(한 장에 40KB 안팎) 마지막 다섯 장을 간직한다.

## 영화, 안아 주기, 편지

```mermaid
flowchart LR
  state["PetState: 첫마디·친구·엽서·그림·기억"] --> shots["Films.of: 실제로 있었던 장면만"] --> screen["FilmScreen"]
  song["PetState.song (없으면 자장가)"] --> box["Synth.film: 영화 길이에 맞춘 오르골"] --> screen
  write["LetterScreen"] --> letters["PetState.letters"] --> due["Letters.due: 그날이 되면"] --> home["홈의 편지 표와 알림"]
```

- 영화에는 기록이 있는 장면만 넣고 AI를 쓰지 않는다. 기억은 "좋아한다"는 것만 글로 보여 주고 나머지는 이름 없는 별로 둔다. 힘든 날의 말(`LocalBrain.inCrisis`)은 넣지 않는다.
- 첫마디(`hello`)는 대화가 600줄에서 잘려도 남는다. 이미 잘린 대화에서는 "처음"이라고 말하지 않는다. 대화를 지우면 함께 지운다.
- 안아 주기는 손가락이 0.75초 가만히 있으면 시작한다(`PetStage.hugged`). 심장 박동은 `PetAnimator`가 세고, 박동마다 `Sfx.HEART`가 소리와 진동을 낸다. 24초(`HUG_SLEEP`) 안으면 잠든다.
- 편지는 AI에 보내지 않는다. 한 달과 1년은 날짜 수가 아니라 같은 날짜에 열린다.

## 방의 깊이와 접힘

`Motion`이 중력 센서와 힌지 센서를 읽어 `Depth`에 넘긴다. 일반 앱이 받는 힌지 각도는 기기에 따라 0·90·180처럼 띄엄띄엄 오므로 그 값을 목표로 용수철이 따라간다. 접히지 않는 폰에서는 두 손가락으로 오므리면 똑같이 낀다.

## 홈 화면 마실

`SYSTEM_ALERT_WINDOW`로 앱 밖에 펫을 띄운다. 창은 넷이다: 손에 잡히는 몸, 손길이 통과하는 장난감과 무대, 키보드와 상태 표시줄을 재는 1px 창. Android 12부터 통과 창은 불투명도 0.8을 넘으면 아래 앱이 터치를 받지 못한다. 가로 화면과 전체 화면에서는 숨는다. 접고 펼치면 `Roam.refit`이 새 화면에 맞춰 자리를 옮긴다. 던졌을 때 벌어지는 일은 `Roam.Fling`에서 고른다. 다른 앱의 내용은 읽지 않고 접근성 권한도 쓰지 않는다.

아이를 꾹 누르면 메뉴가 열린다. 그중 셋은 화면 전체를 무대로 쓰는 `Show`다. 켜져 있는 동안만 무대 창이 터치를 받고, 아래쪽 X를 누르거나 한동안 가만히 두면 화면을 돌려준다.

- 바다(`Sea`): 수면은 1차원 파동 방정식으로 출렁이고, 물의 양은 폰을 어느 쪽으로 기울여도 같게 계산한다. 아이는 부력으로 뜬다.
- 커져라(`Puff`): 누르고 있는 만큼 부풀고, 놓으면 바람이 빠지며 벽에 튕겨 다닌다.
- 별밤(`Night`): 함께한 날마다 금빛 별이 하나씩 뜬다. 하늘을 만지면 별똥별이 떨어지고 아이의 별자리가 그려진다.

```mermaid
stateDiagram-v2
    [*] --> 마실
    마실 --> 메뉴: 꾹 누르기
    메뉴 --> 마실: 바깥 누르기
    메뉴 --> 무대: 바다, 커져라, 별밤
    무대 --> 닫히는중: X 또는 한동안 가만히
    닫히는중 --> 마실: 터치와 아이를 돌려줌
```

## 출시 준비

1. 업로드 키: 프로젝트 루트에 `keystore.properties`(storeFile, storePassword, keyAlias, keyPassword)를 두면 release가 그 키로 서명된다. 없으면 debug 키로 서명된다. 이 파일과 키는 저장소에 올리지 않는다.
2. `gradle.properties`를 채운다. `mongle.reportUrl`은 [신고 받는 곳](docs/report-inbox.md), `mongle.privacyUrl`은 [개인정보처리방침](PRIVACY.md), `mongle.sourceUrl`은 이 저장소의 주소다. 신고 주소가 비어 있으면 신고는 기기의 `reports.jsonl`에만 남는다.
3. Play Console에 넣을 답은 [docs/play-console.md](docs/play-console.md), 언어별 제목과 설명, 출시 노트는 `fastlane/metadata/android`에 있다.
4. `./gradlew bundleRelease`로 AAB를 만든다. 빠뜨린 값이 있으면 끝에 알려 준다.

갈라져 나온 앱은 `-Pmongle.appId=…`로 자기 패키지 이름을 쓰고, `ChatGptAuth`의 `agent_name_hint`도 자기 앱 이름으로 바꾼다.

## 라이선스

[GPL-3.0](LICENSE). 고친 앱을 배포하려면 그 소스도 같은 조건으로 공개해야 한다. App Store에서 배포할 때는 [추가 허용](LICENSE-EXCEPTION.md)이 함께 적용된다. 글꼴 Jua, Baloo 2, Nunito, Mali, M PLUS Rounded 1c, ZCOOL KuaiLe, Huninn은 [SIL OFL 1.1](licenses), AndroidX·Compose·Kotlin 라이브러리는 [Apache-2.0](licenses/Apache-2.0.txt)이다. 몽글은 OpenAI나 Anthropic이 만들거나 보증한 앱이 아니다.
