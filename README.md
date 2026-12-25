# 듀얼앱 설치기 (DualApp Installer)

Shizuku(`uid=2000 shell`)를 이용해 **삼성 듀얼 메신저(DUAL_APP) 프로필**에 메인 프로필의 앱을
터미널 입력 없이 한 번에 복사 설치·실행·삭제하는 가벼운 안드로이드 앱입니다.
v1.0.5부터는 Island·ADB 없이 **안드로이드 업무 프로필(관리 프로필)** 을 직접 만들고 관리할 수 있습니다.
v1.0.6부터는 **게스트(전환형 독립 사용자)** 를 선택하면 `실행` 버튼을 숨기고 `복사 설치`·`삭제`만 제공합니다.
v1.0.7부터는 **실행 로그 패널에서 셸 명령어를 직접 입력해 실행**할 수 있고(단발성 `uid=2000`, 15초 타임아웃), 캡슐 모양 버튼들이 슬림해졌습니다.
v1.0.8부터는 **공식 App Link** `https://pzsx.github.io/open/dualapp`로 앱을 바로 열 수 있고, `?user=96`처럼 원하는 프로필 번호를 붙이면 열리면서 그 프로필이 자동 선택됩니다.

- 패키지: `com.pzlab.dualappinstaller`
- 최소 지원: Android 8.0 (API 26) / target 35
- UI: Kotlin + Jetpack Compose Material 3 (라이트·다크 자동)

## 기능

1. **Shizuku 상태 바** — 미설치 / 미실행 / 권한 필요(`권한 요청` 버튼) / 연결됨(`uid=2000`), 바인더 수신·해제·권한 결과 리스너 등록.
2. **DUAL_APP 유저 자동 탐지** — `pm list users`에서 `DUAL_APP`(95, 96, 97…)을 자동 선택하고, `150`(보안 폴더)을 뺀 다른 보조 사용자(10 Island 등)도 칩으로 전환. 게스트(예: user 11, `FLAG_GUEST`/`FLAG_FULL`)도 칩에 표시됩니다. `새로고침` 버튼.
3. **앱 목록 · 원터치 설치** — 사용자 설치 앱 목록(시스템 전용 앱 제외), 한글/영문 이름·패키지 검색, 대상 프로필 설치 여부 표시.
   - `복사 설치` → `pm install-existing --user <ID> <pkg>` (⚙ 설정의 `설치 시 자동 고정`이 켜져 있으면 자동으로 상단 고정)
   - `실행` → `cmd package resolve-activity --brief --user <ID> <pkg>` 후 `am start --user <ID> -n <component>`
   - `삭제` → 확인 대화상자 후 `pm uninstall --user <ID> <pkg>` (메인 프로필 앱은 유지, 기본은 삭제해도 상단 고정 유지 — ⚙ 설정의 `삭제 시 자동 해제`를 켜면 자동 해제)
   - `게스트`(DUAL_APP·업무 프로필·보안 폴더가 아닌 전환형 독립 사용자)를 선택하면 `실행` 버튼을 숨기고 `복사 설치`·`삭제`만 표시하며, 대상 프로필 카드에 `게스트는 설치·삭제만 지원합니다. 실행은 전환 후 이용하세요.` 안내를 보여 줍니다. ViewModel에서도 게스트에 `launchApp` 호출을 차단합니다.
4. **상단 고정 · 순서 지정** — 복사 설치하면 자동 고정(⚙ 설정에서 끌 수 있음), 해제는 ★ 버튼으로 직접. 고정 앱이 2개 이상이면 `위로`·`아래로` 버튼으로 순서 변경. 고정 목록은 `SharedPreferences`에 저장되며 최초 설치 시에만 `com.pickle.client`가 기본 고정됩니다.
5. **듀얼 메신저 설정 열기** — `DUAL_APP` 프로필이 없을 때 대상 프로필 카드의 `듀얼 메신저 설정 열기` 버튼으로 삼성 듀얼 메신저 설정 화면을 바로 엽니다(지원되지 않는 기기에서는 일반 설정으로 안전하게 대체).
6. **결과 로그 · 명령어 입력 · SSAID 크래시 감지** — 하단 `실행 로그` 패널은 기본 숨김(⚙ 설정의 `실행 로그 표시`를 켜면 홈 화면 아래에 접힌 상태로 나타나고, 헤더를 누르면 펼쳐 표시).
   - **명령어 입력(v1.0.7)**: 펼친 패널의 입력창에 단발성 셸 명령어를 입력하고 `실행` — Shizuku 셸(`uid=2000`)에서 `sh -c <command>`로 실행하며 stdin·대화형 터미널은 지원하지 않습니다. stdout/stderr/exit code가 기존 로그 아래에 블록으로 추가됩니다.
   - **안전장치**: 15초 타임아웃(초과 시 프로세스 강제 종료 후 `[시간 초과 15초]` 로그), 빈 입력 무시, 실행 중 버튼 비활성·로딩 표시, Shizuku 미연결 시 안내 메시지(크래시 없음).
   - **편의 기능**: `복사`(전체 로그 클립보드 복사), `지우기`, 최근 실행한 명령어 칩(최대 5개, `SharedPreferences` 저장, 한 줄 가로 스크롤, 기록이 없으면 `pm list users` 등 기본 추천 칩).
   - 실행 후 1.5초 뒤 `logcat -b events -b crash -d -t 50`에서 `generateSsaidLocked` / `Ssaid settings not accessible` / `IllegalStateException`을 감지하면 전용 경고 카드 하나만 `⚠️ SSAID 크래시 감지: 삼성 설정 → 듀얼 메신저 OFF → 재부팅 → ON으로 새 프로필 생성 필요`를 표시합니다.
7. **도움말(`?`)** — 상단 바에서 사전 준비·자동 탐지·버튼 설명·상단 고정·SSAID 대처·실행 로그 명령어 입력·재발 방지 팁을 간단히 확인.
8. **설정(⚙)** — 상단 바의 ⚙ 버튼으로 설정 화면을 엽니다(뒤로 가기로 홈 복귀). `dualapp_settings` SharedPreferences에 저장되는 토글:
   - `설치 시 자동 고정`(기본 ON) — 복사 설치 성공 시 상단 고정
   - `삭제 시 자동 해제`(기본 OFF) — 프로필에서 삭제 성공 시 상단 고정 해제
   - `실행 로그 표시`(기본 OFF) — 홈 화면의 실행 로그 패널 표시 여부(펼치면 명령어 입력·실행 가능)
   - v1.0.7 UI: Material 3 기본 48dp 최소 터치 영역을 `LocalMinimumInteractiveComponentSize = 0.dp`로 해제하고 모든 캡슐 버튼(`SlimButton`·`SlimTonalButton`·`SlimOutlinedButton`·`SlimTextButton`)과 프로필 칩을 26~34dp 높이로 축소했습니다.
9. **공식 App Link (v1.0.8)** — `https://pzsx.github.io/open/dualapp`(host `pzsx.github.io`, pathPrefix `/open/dualapp`, `android:autoVerify="true"`)로 앱이 열립니다. 링크는 `https://pzsx.github.io/.well-known/assetlinks.json`의 release 서명 지문으로 검증됩니다.
   - `?user=96` 쿼리가 있으면 해당 번호의 프로필이 목록에 있을 때 자동 선택하고(`selectUser`), 없으면 기본 프로필을 선택한 뒤 안내 메시지를 보여 줍니다. 프로필 목록을 아직 못 받았으면 셸 연결 후 첫 목록에서 적용합니다. 순수 파싱 규칙은 `core/DeepLinkLogic`(단위 테스트 포함).
   - 앱 미설치 시 보이는 안내 페이지: `https://pzsx.github.io/open/dualapp/` (최신 GitHub Release 다운로드 링크).
10. **앱 업데이트 (GitHub Releases)** — 설정 화면의 `앱 업데이트`에서 현재 버전(`v1.0.8-261225`, versionCode 9)을 보여 주고 `업데이트 확인`으로 공개 저장소 `Pzsx/dualapp-installer`의 `releases/latest`를 확인합니다. 새 버전이 있으면 릴리스 노트와 함께 `다운로드 및 설치`, 최신 버전이면 `최신 버전 다시 받기`로 재설치할 수 있습니다. 실제 다운로드 진행률(`%`, 받은 용량 / 전체 MB)을 표시하고 완료 시 100% 상태를 유지하며, `cacheDir/updates/<file>.apk`에 저장해 `FileProvider`로 안드로이드 설치 화면(`ACTION_VIEW` + `application/vnd.android.package-archive`)을 엽니다. `앱 설치 허용`이 꺼져 있으면 `ACTION_MANAGE_UNKNOWN_APP_SOURCES` 설정을 대신 엽니다. 추가 권한: `INTERNET`, `REQUEST_INSTALL_PACKAGES`.
11. **업무 프로필 만들기 · 삭제 (v1.0.5)** — ⚙ 설정 화면의 `업무 프로필` 영역에서 현재 상태를 확인합니다.
    - 상태 표시: `pm list users` 플래그(`FLAG_MANAGED_PROFILE = 0x20`)와 `UserManager.getUserProfiles()` / `UserManager.isManagedProfile()`로 감지하며 user id를 `10`으로 고정하지 않습니다. 오너(0)·Secure Folder(150)·`DUAL_APP`은 제외하고, 이미 업무 프로필(Island 등)이 있으면 `이미 업무 프로필이 있습니다 (user 10 · Island)`처럼 그대로 보여 줍니다.
    - `업무 프로필 만들기` — 업무 프로필이 없고 OS가 허용할 때(`PackageManager.FEATURE_MANAGED_USERS`, `DevicePolicyManager.isProvisioningAllowed(ACTION_PROVISION_MANAGED_PROFILE)`) 시스템 업무 프로필 설정 화면(`DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE` + `EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME` → `WorkProfileAdminReceiver`)을 엽니다. 승인은 시스템 확인 화면에서 한 번만 합니다.
    - 시스템이 새 프로필을 만들면서 이 앱을 프로필에 복사하고 `WorkProfileAdminReceiver`를 프로필 소유자(profile owner)로 지정합니다. 프로필 안에서 `ACTION_PROVISIONING_SUCCESSFUL`(`ProvisioningSuccessActivity`) / `ACTION_PROFILE_PROVISIONING_COMPLETE`(`WorkProfileAdminReceiver`)를 받아 `setProfileName("업무 프로필")`·`setProfileEnabled()`로 프로필을 활성화합니다.
    - 만든 프로필은 홈 화면 대상 프로필 칩 `업무 프로필 (10)`(OS가 배정한 id)로 바로 선택해 복사 설치할 수 있습니다.
    - `업무 프로필 삭제` — 이 앱이 만든 프로필(`ownedByThisApp`)에만 표시되며, 확인 대화상자 후 Shizuku 셸의 `pm remove-user <id>`로 삭제합니다. Shizuku가 없거나 삭제에 실패하면 `설정 → 계정 및 백업 → 계정 관리 → 업무 탭 → 업무 프로필 삭제` 안내와 `계정 설정 열기` 버튼을 보여 줍니다. 다른 앱이 만든 프로필은 안내만 표시합니다.
    - 업무 프로필은 기기당 하나만 만들 수 있습니다. 지우기는 이 앱의 `업무 프로필 삭제` 또는 설정의 `업무 프로필 삭제`를 이용하며, 이 앱을 삭제해도 업무 프로필이 남아 있을 수 있습니다. 추가 매니페스트: `WorkProfileAdminReceiver`(`BIND_DEVICE_ADMIN`, `res/xml/device_admin.xml`, `DEVICE_ADMIN_ENABLED`·`PROFILE_PROVISIONING_COMPLETE`), `ProvisioningSuccessActivity`(`PROVISIONING_SUCCESSFUL`, `BIND_DEVICE_ADMIN`), `<queries>`의 `PROVISION_MANAGED_PROFILE`.

## 구조

- `ShizukuController` — Shizuku 바인더/권한 리스너와 `Shizuku.bindUserService`로 셸 UserService 바인딩 (`run` 내부 명령, `runQuick` 로그 패널 단발 명령 15초 타임아웃).
- `ShellUserService` — Shizuku 셸 프로세스(`uid=2000`)에서 `ProcessBuilder("/system/bin/sh", "-c", ...)`로 명령 실행. AIDL: `IUserService.aidl` (`runCommand` 30초, `runCommandTimeout` 호출자 지정 타임아웃).
- `core/` — 순수 로직·파서(단위 테스트 대상): `PmUsersParser`, `InstalledPackagesParser`, `ResolveActivityParser`, `SsaidCrashDetector`, `ShellOutput`, `CommandConsoleLogic`(명령어 정규화·히스토리 5개·결과 포맷), `DeepLinkLogic`(App Link 경로·`?user=` 파싱), `PinnedAppsLogic`, `UpdateLogic`, `WorkProfileLogic`(업무 프로필 플래그·상태·문구), `GuestModeLogic`(게스트 판별·실행 버튼 표시/차단 규칙).
- `workprofile/` — `WorkProfileManager`(`DevicePolicyManager`/`UserManager` 상태 읽기, 프로비저닝 인텐트, 프로필 활성화), `WorkProfileAdminReceiver`(프로필 소유자 device admin), `ProvisioningSuccessActivity`(프로비저닝 완료 처리).
- `update/` — `UpdateChecker`(GitHub `releases/latest` 조회·APK 다운로드, `HttpURLConnection`), `UpdateInstaller`(`FileProvider` + 시스템 설치 화면), `UpdateState`/`DownloadProgress`.
- `SettingsStore` — ⚙ 설정 토글(`dualapp_settings` SharedPreferences).
- `MainViewModel` / `ui/HomeScreen.kt` / `ui/SettingsScreen.kt` — 상태·명령 실행·Compose 화면.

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
3. 대상 프로필(DUAL_APP 또는 업무 프로필) 선택 → 앱 목록에서 `복사 설치` → `실행`

> 업무 프로필 **만들기/활성화**는 Shizuku 없이도 됩니다(안드로이드 표준 프로비저닝 + device admin). 프로필 안으로 앱을 복사 설치하려면 Shizuku 셸이 필요합니다.
> 업무 프로필 삭제는 Shizuku가 연결되어 있으면 앱에서 바로 하고, 아니면 설정 → 계정 및 백업 → 계정 관리 → 업무 탭 → 업무 프로필 삭제를 안내합니다.

> 무선 디버깅은 설치·실행이 끝난 뒤 꺼도 Shizuku가 재부팅 전까지 유지됩니다. 재부팅 뒤에는 Shizuku를 다시 시작해야 합니다.
