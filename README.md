# 초간단생리달력 (My Cycle) — 깔끔한 카드형 생리 주기 앱

매달 찾아오는 생리 주기를 간단하게 기록하고 다음 생리 예정일·배란일·가임기를 한눈에 확인하는 안드로이드 네이티브 앱입니다. **`com.jootaanim.mycycle` · v1.0.5 (versionCode 6) · Kotlin · minSdk 26 / targetSdk 36**

> v1.0.5: Google Play Billing을 `7.1.1` → **`8.3.0`**으로 업그레이드했습니다(Play Console의 8.0.0 이상 요구 대응). 8.x API(`QueryProductDetailsResult`, `oneTimePurchaseOfferDetailsList`, `PendingPurchasesParams`, `enableAutoServiceReconnection()`)를 반영했고, v1.0.4의 인앱 결제 **광고 제거**(`remove_ads`, 1회성 영구 · ₩2,900)·구매 복원·즉시 배너 숨김·10개 언어·기록·백업은 그대로입니다.

- 웹 소개: <https://jootaanim.github.io/my-cycle/>
- 개인정보처리방침: <https://jootaanim.github.io/my-cycle/privacy-policy.html>
- 패키지(Play applicationId): `com.jootaanim.mycycle` (Play 전역에서 `com.mycycle.app` 이 이미 다른 개발자 앱에 사용 중이어서 2026-12-27 변경 · 코드 namespace는 `com.mycycle.app` 유지)

## 기능

- **오늘 탭**: 헤더(오늘 날짜), 주간 캘린더 스트립(선택 날짜 강조, 생리일·가임기·배란 점, 일/토 색 구분), `생리 시작` / `생리 종료` 버튼, 커스텀 Canvas 원형 도넛 게이지(D-day·예정일·상태 배지), 최근 주기 기록 3칸 카드(+ 기록 추가, 빈 칸은 이전 기록 추가)
- **달력 탭**: 월간 캘린더 그리드(생리 기록일, 다음 예상 생리일, 가임기, 배란일, 오늘 구분), 이전/다음 달·오늘 이동, 선택 날짜 상태·기록 수정/삭제·추가, 생리 시작/종료
- **설정 탭**: 평균 주기 길이(20~45일), 평균 생리 기간(2~10일), 실제 평균 주기 자동 반영 스위치, 계산 기준 안내, JSON 백업 내보내기/가져오기, 전체 기록 초기화, 개인정보처리방침 링크, 앱 버전, **광고 제거(인앱 결제)·구매 복원**
- **데이터 저장**: 생리 기록·설정까지 기기 내부 SharedPreferences + org.json만 사용(외부 서버 전송 없음). release 빌드에는 샘플 기록을 넣지 않아 빈 상태에서 시작합니다. JSON 백업에는 생리 기록과 설정이 포함됩니다(예전 버전 백업에 있던 사용하지 않는 키는 읽지 않고 무시).
- **광고**: 하단 탭바 바로 위 고정 적응형 배너(Google AdMob `play-services-ads:24.9.0`). 루트는 `[본문(weight 1)] / [배너 슬롯] / [탭바]` 세로 3단 구조라 배너·탭바가 본문을 가리지 않는다(배너 슬롯 위 1dp 구분선, 로드 전·실패 시 슬롯 `GONE`으로 높이 0).
- **광고 제거 인앱 결제(v1.0.4~v1.0.5)**: 설정 탭 맨 아래의 `광고 제거` 카드에서 1회성 비소모성 상품 `remove_ads`(기본 표시가 ₩2,900, Play 연결 시 `formattedPrice` 실시간 사용)를 Google Play Billing(`billing-ktx:8.3.0`)으로 구매한다. `구매 복원` 버튼과 앱 시작·복귀 시 `queryPurchasesAsync(INAPP)` 자동 복원을 지원하고, 승인되지 않은 구매는 `acknowledgePurchase`로 즉시 승인한다. 구매가 확인되면 배너 슬롯을 즉시 `GONE`으로 숨기고(본문이 그만큼 넓어져 여백이 바로 복구된다) 재로드를 막으며, `SharedPreferences("billing_prefs")` 캐시로 오프라인·재시작 뒤에도 광고를 숨긴다. 구매 후에는 **`광고 제거 완료 ✓`** 배지를 보여 준다. Play 스토어가 없는 에뮬레이터·Robolectric에서는 크래시 없이 안내 문구로 대체한다. 결제 UI는 `res/values/bools.xml`의 `billing_enabled`(스토어용 `true`, 광고 없는 개인용 빌드는 `false`)로 분리한다.
- **디자인**: 깔끔한 카드형 `#F2F4F6` 배경, 22dp 둥근 화이트 카드, 로즈/코랄 포인트(`#E85D75` / `#F04452`), 가임기·배란 민트(`#00B894`), 토요일 블루(`#3182F6`), 다크 모드 대응.

## 다국어(10개 언어, v1.0.1)

- 기본 `values/` 는 영어(`Simple Period Tracker`), 한국어는 `values-ko`(`초간단생리달력`). 나머지 8개 언어: `values-ja` · `values-zh-rTW` · `values-es` · `values-pt-rBR` · `values-de` · `values-fr` · `values-in` · `values-vi`.
- 그 밖의 지역 기기는 기본 영어로 폴백합니다.
- 날짜·요일 표기는 `java.time` 패턴을 언어별 리소스로 지정해 현지화하고, `res/xml/locales_config.xml` + `android:localeConfig` 로 Android 13+ 앱별 언어를 지원합니다.

## 권한

- `INTERNET`, `ACCESS_NETWORK_STATE`, `com.google.android.gms.permission.AD_ID` — AdMob 배너 광고
- `com.android.vending.BILLING` — Google Play 인앱 결제(광고 제거, `remove_ads`) — Google Play Billing 라이브러리가 선언
- 그 밖의 권한은 요청하지 않습니다. (AdMob 병합 권한 `ACCESS_ADSERVICES_*`, `WAKE_LOCK`, `FOREGROUND_SERVICE` 포함)

## 주기 계산 기준

- 다음 생리 예정일 = 마지막 생리 시작일 + 평균 주기 길이
- 배란일 = 다음 생리 예정일 − 14일
- 가임기 = 배란일 − 5일 ~ 배란일 + 1일
- 기록이 2개 이상이고 “실제 평균 주기 자동 반영”이 켜져 있으면 연속 시작일 간격(15~60일만 유효)의 평균을 반올림해 주기 길이로 사용
- 진행 중인 생리는 시작일부터 오늘까지를 생리일로 보고, 종료하면 선택한 날짜를 종료일로 저장
- 예측은 참고용이며 의료 진단·피임 목적으로 사용하지 않습니다.

## AdMob

| 항목 | 값 |
| --- | --- |
| AdMob 계정 | `psdus0331@gmail.com` (게시자 `pub-4656291081553950`) |
| AdMob 앱 | **초간단생리달력** (AdMob 콘솔 등록명은 '나의 주기', Android, 앱 내부 ID `2978997339`) |
| 앱 ID (release) | `ca-app-pub-4656291081553950~2978997339` |
| 배너 광고 단위 | `banner_main` — `ca-app-pub-4656291081553950/1374629444` |
| 디버그 변형 | Google 공식 테스트 앱 ID `ca-app-pub-3940256099942544~3347511713` / 테스트 배너 `ca-app-pub-3940256099942544/6300978111` |

- 앱 ID는 `app/build.gradle.kts`의 `manifestPlaceholders["admobAppId"]`(debug 블록에서 테스트 ID로 덮어씀), 배너 단위 ID는 `app/src/main/res/values/strings.xml`(release) / `app/src/debug/res/values/strings.xml`(debug)에 분리되어 있습니다.
- `app-ads.txt`는 `https://jootaanim.github.io/app-ads.txt`에 이미 게시·승인되어 있습니다.

## 빌드

```bash
. /workspace/tools/env.sh
export PATH=$ANDROID_HOME/build-tools/36.0.0:$PATH

# 디버그
./gradlew assembleDebug --no-daemon

# 테스트 (Robolectric API 35 · debug/release 변형)
./gradlew testDebugUnitTest testReleaseUnitTest --no-daemon

# 릴리스 서명 APK / AAB (서명 키는 저장소 밖에서 주입)
RELEASE_SIGNING_PROPERTIES=/path/to/keystore.properties ./gradlew assembleRelease bundleRelease --no-daemon
```

- 업로드 서명 키: `downloads/my-cycle-keystore/my-cycle-upload.jks` (로컬 전용, Git에 커밋 금지 — `.gitignore` 처리). v1+v2+v3 서명 활성화.
- 산출물: `app/build/outputs/apk/release/app-release.apk`, `app/build/outputs/bundle/release/app-release.aab`

## 저장소 구조

```
app/
  src/main/java/com/mycycle/app/
    MainActivity.kt        탭·상태·다이얼로그·백업·광고(AdMob)·광고 제거 결제 연동
    AdFreeStore.kt         광고 제거 상태 캐시(SharedPreferences "billing_prefs")
    BillingManager.kt      Google Play Billing 8.3.0 — remove_ads 구매·복원·승인
    AppLocale.kt           현재 언어 리소스·로케일(날짜 포맷) 연결 도우미
    TodayScreen.kt         오늘 탭(주간 스트립·게이지 카드·최근 기록)
    CalendarScreen.kt      달력 탭(월간 그리드·선택 날짜 상세)
    SettingsScreen.kt      설정 탭(주기 설정·계산 기준·백업·정보)
    DonutGaugeView.kt      원형 도넛 게이지 커스텀 뷰
    CycleModels.kt         모델·날짜 표기 도우미
    CycleCalculator.kt     주기 계산·기록 조작 순수 로직
    CycleStore.kt          SharedPreferences 저장·JSON 백업 코덱
    Ui.kt / MyCycleApp.kt  공통 UI 헬퍼·CrashLog
  src/main/res/values/strings.xml      기본(영어) 문자열 · values-*： 9개 언어(ko·ja·zh-rTW·es·pt-rBR·de·fr·in·vi)
  src/main/res/values/bools.xml       billing_enabled (스토어 true / 개인용 무광고 빌드 false)
  src/main/res/xml/locales_config.xml 지원 언어 목록(Android 13+ 앱별 언어)
  src/debug/res/values/strings.xml   디버그용 테스트 배너 단위 ID
  src/test/java/com/mycycle/app/     CycleCalculatorTest · BackupCodecTest · MainActivityTest · LocaleSwitchTest · BillingTest(Robolectric API 35)
docs/                      GitHub Pages (index.html · privacy-policy.html · icon-512.png)
.github/workflows/android.yml       테스트 + debug/release 빌드 검증 CI
```
