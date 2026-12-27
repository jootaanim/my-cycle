# 초간단생리달력 (My Cycle) — 토스 스타일 생리 주기 앱

매달 찾아오는 생리 주기를 간단하게 기록하고 다음 생리 예정일·배란일·가임기를 한눈에 확인하는 안드로이드 네이티브 앱입니다. 매일 약 먹을 시간을 알려 주는 **로컬 복약 알림**과 오늘의 **복용 완료 체크**도 함께 제공합니다. **`com.jootaanim.mycycle` · v1.0.1 (versionCode 2) · Kotlin · minSdk 26 / targetSdk 36**

- 웹 소개: <https://jootaanim.github.io/my-cycle/>
- 개인정보처리방침: <https://jootaanim.github.io/my-cycle/privacy-policy.html>
- 패키지(Play applicationId): `com.jootaanim.mycycle` (Play 전역에서 `com.mycycle.app` 이 이미 다른 개발자 앱에 사용 중이어서 2026-12-27 변경 · 코드 namespace는 `com.mycycle.app` 유지)

## 기능

- **오늘 탭**: 헤더(오늘 날짜), 주간 캘린더 스트립(선택 날짜 강조, 생리일·가임기·배란 점, 일/토 색 구분), `생리 시작` / `생리 종료` 버튼, 커스텀 Canvas 원형 도넛 게이지(D-day·예정일·상태 배지), 최근 주기 기록 3칸 카드(+ 기록 추가, 빈 칸은 이전 기록 추가)
- **달력 탭**: 월간 캘린더 그리드(생리 기록일, 다음 예상 생리일, 가임기, 배란일, 오늘 구분), 이전/다음 달·오늘 이동, 선택 날짜 상태·기록 수정/삭제·추가, 생리 시작/종료
- **복약 알림(로컬 알림)**: 설정 탭의 **복약 알림** 카드에서 ON/OFF 스위치, 매일 알림 시각(TimePicker · 기본 21:00), 알림 제목·문구 커스터마이즈(기본 “약 먹을 시간입니다” · “오늘의 기록도 함께 챙겨 보세요”), 잠금화면·알림 단순 문구 표시(예: “오늘의 일정 알림”), 복용·휴약 주기 표시(선택: 복용 N일 / 휴약 M일)를 설정합니다.
  - Android 13+에서는 스위치를 켤 때 `POST_NOTIFICATIONS` 권한을 요청합니다.
  - `AlarmManager.setAndAllowWhileIdle`(정확한 알람 권한 불필요)로 다음 알림을 예약하고, `PillReminderReceiver`가 알림 표시 후 다음 날을 재예약합니다. `PillBootReceiver`가 재부팅(`BOOT_COMPLETED`)·앱 업데이트·시간대 변경 시 재등록합니다.
  - NotificationChannel `pill_reminder`(복약 알림), 알림 탭 시 `MainActivity`의 오늘 탭으로 이동.
  - 스위치가 켜져 있으면 오늘 탭에 **오늘의 약** 카드가 나타나 `복용 완료` 체크(날짜별 로컬 저장)와 복용·휴약 주기 표시를 제공합니다.
- **설정 탭**: 평균 주기 길이(20~45일), 평균 생리 기간(2~10일), 실제 평균 주기 자동 반영 스위치, 복약 알림 카드, 계산 기준 안내, JSON 백업 내보내기/가져오기, 전체 기록 초기화, 개인정보처리방침 링크, 앱 버전
- **데이터 저장**: 생리 기록·설정·복약 알림 설정·복용 완료 체크까지 기기 내부 SharedPreferences + org.json만 사용(외부 서버 전송 없음). release 빌드에는 샘플 기록을 넣지 않아 빈 상태에서 시작합니다. JSON 백업에도 복약 알림 설정·복용 완료 체크가 포함됩니다.
- **광고**: 하단 탭바 바로 위 고정 적응형 배너(Google AdMob `play-services-ads:24.9.0`). 루트는 `[본문(weight 1)] / [배너 슬롯] / [탭바]` 세로 3단 구조라 배너·탭바가 본문을 가리지 않는다(배너 슬롯 위 1dp 구분선, 로드 전·실패 시 슬롯 `GONE`으로 높이 0).
- **디자인**: 토스 스타일 `#F2F4F6` 배경, 22dp 둥근 화이트 카드, 로즈/코랄 포인트(`#E85D75` / `#F04452`), 가임기·배란 민트(`#00B894`), 토요일 블루(`#3182F6`), 다크 모드 대응.

## 다국어(10개 언어, v1.0.1)

- 기본 `values/` 는 영어(`Simple Period Tracker`), 한국어는 `values-ko`(`초간단생리달력`). 나머지 8개 언어: `values-ja` · `values-zh-rTW` · `values-es` · `values-pt-rBR` · `values-de` · `values-fr` · `values-in` · `values-vi`.
- 그 밖의 지역 기기는 기본 영어로 폴백합니다.
- 날짜·요일 표기는 `java.time` 패턴을 언어별 리소스로 지정해 현지화하고, `res/xml/locales_config.xml` + `android:localeConfig` 로 Android 13+ 앱별 언어를 지원합니다.
- 저장해 둔 복약 알림 제목·문구가 비어 있으면 기기 언어의 기본 문구를 표시합니다.

## 권한

- `INTERNET`, `ACCESS_NETWORK_STATE`, `com.google.android.gms.permission.AD_ID` — AdMob 배너 광고
- `POST_NOTIFICATIONS` — Android 13+ 복약 알림 표시(스위치를 켤 때 요청)
- `RECEIVE_BOOT_COMPLETED` — 재부팅 후 복약 알림 예약 복원
- 정확한 알람 권한(`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`)은 사용하지 않습니다.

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
    MainActivity.kt        탭·상태·다이얼로그·백업·광고(AdMob)
    AppLocale.kt           현재 언어 리소스·로케일(날짜 포맷) 연결 도우미
    TodayScreen.kt         오늘 탭(주간 스트립·게이지 카드·최근 기록)
    CalendarScreen.kt      달력 탭(월간 그리드·선택 날짜 상세)
    SettingsScreen.kt      설정 탭(주기 설정·계산 기준·백업·정보)
    DonutGaugeView.kt      원형 도넛 게이지 커스텀 뷰
    CycleModels.kt         모델·날짜 표기 도우미
    CycleCalculator.kt     주기 계산·기록 조작 순수 로직
    CycleStore.kt          SharedPreferences 저장·JSON 백업 코덱
    PillModels.kt          복약 알림 설정·복용/휴약 계산·알림 문구 로직
    PillReminder.kt        AlarmManager 예약·NotificationChannel·리시버(복약 알림)
    Ui.kt / MyCycleApp.kt  공통 UI 헬퍼·CrashLog
  src/main/res/values/strings.xml      기본(영어) 문자열 · values-*： 9개 언어(ko·ja·zh-rTW·es·pt-rBR·de·fr·in·vi)
  src/main/res/xml/locales_config.xml 지원 언어 목록(Android 13+ 앱별 언어)
  src/debug/res/values/strings.xml   디버그용 테스트 배너 단위 ID
  src/test/java/com/mycycle/app/     CycleCalculatorTest · PillCalculatorTest · BackupCodecTest · PillReminderTest · MainActivityTest · LocaleSwitchTest(Robolectric API 35)
docs/                      GitHub Pages (index.html · privacy-policy.html · icon-512.png)
.github/workflows/android.yml       테스트 + debug/release 빌드 검증 CI
```
