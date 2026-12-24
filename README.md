# 듀얼앱 설치기 (DualApp Installer)

Shizuku(`uid=2000 shell`)를 이용해 **삼성 듀얼 메신저(DUAL_APP) 프로필**에 메인 프로필의 앱을
터미널 입력 없이 한 번에 복사 설치·실행·삭제하는 가벼운 안드로이드 앱입니다.

- 패키지: `com.pzlab.dualappinstaller`
- 최소 지원: Android 8.0 (API 26) / target 35
- UI: Kotlin + Jetpack Compose Material 3 (라이트·다크 자동)

## 기능

1. **Shizuku 상태 바** — 미설치 / 미실행 / 권한 필요(`권한 요청` 버튼) / 연결됨(`uid=2000`), 바인더 수신·해제·권한 결과 리스너 등록.
2. **DUAL_APP 유저 자동 탐지** — `pm list users`에서 `DUAL_APP`(95, 96, 97…)을 자동 선택하고, `150`(보안 폴더)을 뺀 다른 보조 사용자(10 Island 등)도 칩으로 전환. `새로고침` 버튼.
3. **앱 목록 · 원터치 설치** — 사용자 설치 앱 목록(시스템 전용 앱 제외), 한글/영문 이름·패키지 검색, 대상 프로필 설치 여부 표시.
   - `복사 설치` → `pm install-existing --user <ID> <pkg>` (성공 시 자동으로 상단 고정)
   - `실행` → `cmd package resolve-activity --brief --user <ID> <pkg>` 후 `am start --user <ID> -n <component>`
   - `삭제` → 확인 대화상자 후 `pm uninstall --user <ID> <pkg>` (메인 프로필 앱은 유지, 삭제해도 상단 고정 유지 — 해제는 ★ 버튼으로 직접)
4. **상단 고정 · 순서 지정** — 복사 설치하면 자동 고정, 해제는 ★ 버튼으로 직접. 고정 앱이 2개 이상이면 `위로`·`아래로` 버튼으로 순서 변경. 고정 목록은 `SharedPreferences`에 저장되며 최초 설치 시에만 `com.pickle.client`가 기본 고정됩니다.
5. **듀얼 메신저 설정 열기** — `DUAL_APP` 프로필이 없을 때 대상 프로필 카드의 `듀얼 메신저 설정 열기` 버튼으로 삼성 듀얼 메신저 설정 화면을 바로 엽니다(지원되지 않는 기기에서는 일반 설정으로 안전하게 대체).
6. **결과 로그 · SSAID 크래시 감지** — 하단 `실행 로그` 패널은 기본 접힘 상태이며, 헤더를 누르면 최근 명령 출력을 펼쳐 표시합니다. 실행 후 1.5초 뒤 `logcat -b events -b crash -d -t 50`에서 `generateSsaidLocked` / `Ssaid settings not accessible` / `IllegalStateException`을 감지하면 전용 경고 카드 하나만 `⚠️ SSAID 크래시 감지: 삼성 설정 → 듀얼 메신저 OFF → 재부팅 → ON으로 새 프로필 생성 필요`를 표시합니다.
7. **도움말(`?`)** — 상단 바에서 사전 준비·자동 탐지·버튼 설명·상단 고정·SSAID 대처·재발 방지 팁을 간단히 확인.

## 구조

- `ShizukuController` — Shizuku 바인더/권한 리스너와 `Shizuku.bindUserService`로 셸 UserService 바인딩.
- `ShellUserService` — Shizuku 셸 프로세스(`uid=2000`)에서 `ProcessBuilder("/system/bin/sh", "-c", ...)`로 명령 실행. AIDL: `IUserService.aidl`.
- `core/` — 순수 로직·파서(단위 테스트 대상): `PmUsersParser`, `InstalledPackagesParser`, `ResolveActivityParser`, `SsaidCrashDetector`, `ShellOutput`, `PinnedAppsLogic`.
- `MainViewModel` / `ui/HomeScreen.kt` — 상태·명령 실행·Compose 화면.

## 빌드 · 테스트

GitHub Actions(`.github/workflows/build-apk.yml` → `scripts/ci-build.sh`, `scripts/publish-release.sh`)에서 JDK 17로 `testDebugUnitTest` → `lintDebug` → `assembleRelease`를 실행하고
`v<versionName>-<YYMMDD>` 태그로 GitHub Release에 서명된 APK를 올립니다. 서명 키는 저장소 Secrets
(`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`)의 PKCS12 키스토어(alias `dualapp`)를 사용합니다.

로컬 빌드:

```bash
./gradlew testDebugUnitTest assembleRelease
```

## 사용 전 준비

1. Shizuku 앱 설치 → 무선 디버깅 ON → Shizuku 서비스 시작
2. 이 앱에서 `권한 요청` → 허용
3. 대상 프로필(DUAL_APP) 선택 → 앱 목록에서 `복사 설치` → `실행`

> 무선 디버깅은 설치·실행이 끝난 뒤 꺼도 Shizuku가 재부팅 전까지 유지됩니다. 재부팅 뒤에는 Shizuku를 다시 시작해야 합니다.
