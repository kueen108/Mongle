# AI 답변 신고 받는 곳 만들기

Google Play는 AI가 글을 만드는 앱에 [앱 안 신고 기능](https://support.google.com/googleplay/android-developer/answer/13985936)을 요구한다. 몽글은 신고를 `mongle.reportUrl`로 보낸다. 서버 없이 Google 스프레드시트로 받을 수 있다.

1. 새 Google 스프레드시트를 만들고 **확장 프로그램 > Apps Script**를 연다.
2. 아래 코드를 붙여 넣고 저장한다.
3. **배포 > 새 배포 > 웹 앱**을 고른다. 실행 계정은 **나**, 액세스 권한은 **모든 사용자**로 둔다.
4. 나온 `https://script.google.com/macros/s/…/exec` 주소를 `gradle.properties`의 `mongle.reportUrl`에 넣고 다시 빌드한다.

```js
const KEEP_DAYS = 90; // 개인정보처리방침에 적은 보관 기간과 같게 둔다.

function doPost(e) {
  const lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    const r = JSON.parse(e.postData.contents);
    // =, +, -, @로 시작하는 글이 수식으로 실행되지 않게 한다.
    const safe = (v, n) => "'" + String(v === undefined ? "" : v).slice(0, n);
    const sheet = SpreadsheetApp.getActiveSpreadsheet().getSheets()[0];
    sheet.appendRow([new Date(), safe(r.reason, 40), safe(r.text, 4000), safe(r.version, 20)]);
    return ContentService.createTextOutput('{"ok":true}').setMimeType(ContentService.MimeType.JSON);
  } finally {
    lock.releaseLock();
  }
}

/** 트리거 메뉴에서 하루에 한 번 실행하도록 걸어 둔다. */
function removeOld() {
  const sheet = SpreadsheetApp.getActiveSpreadsheet().getSheets()[0];
  const limit = Date.now() - KEEP_DAYS * 86400000;
  for (let i = sheet.getLastRow(); i >= 1; i--) {
    const at = sheet.getRange(i, 1).getValue();
    if (at instanceof Date && at.getTime() < limit) sheet.deleteRow(i);
  }
}
```

확인하기:

```sh
curl -L -H 'Content-Type: application/json' -d '{"text":"시험","reason":"기타","version":"0"}' 'https://script.google.com/macros/s/…/exec'
```

`{"ok":true}`가 나오고 시트에 한 줄이 늘면 된다. 다른 서버를 써도 된다. JSON POST(`text`, `reason`, `version`, `at`)를 받고 `{"ok":true}`로 답하면 앱은 성공으로 본다. 주소는 공개 소스와 APK에서 누구나 볼 수 있으므로 비밀 값을 넣지 않는다.
