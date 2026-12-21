# 原・語 YUAN・YU 族語學習 App（Android）

網站版「原住民族語 AI 教學平台」的原生 Android App。Kotlin + XML 版面 + ViewBinding，後端沿用網站既有的 FastAPI／Firebase。

## 一次性環境設定（已完成）
- JDK 17（Homebrew openjdk@17）、Android SDK 在 `~/Library/Android/sdk`
- `~/.zshrc` 已加入 `ANDROID_HOME`、`adb`/`emulator`/`sdkmanager`/`code` 的 PATH（開新的終端機才會生效）
- 不需要開 Android Studio；`gradle.properties` 已把 Gradle 記憶體壓在 1.5GB（8GB RAM 的 Mac）

## 每次開發怎麼做
在 VS Code 開啟本資料夾，按 ⌘⇧P →「Tasks: Run Task」，或直接用終端機：

```bash
# 1. 啟動模擬器（開著不要關，約 1–2 分鐘開機）
emulator -avd Pixel_8 -no-snapshot-save -gpu host -memory 2048

# 2. 編譯、安裝並開啟 App
./gradlew installDebug && adb shell am start -n com.group15.yuanyu/.ui.login.LoginActivity

# 3. 看 App 的 log
adb logcat --pid=$(adb shell pidof com.group15.yuanyu)

# 4. 截圖（寫報告用）
adb exec-out screencap -p > screenshot.png
```
⌘⇧B 預設執行 Build。改完程式碼重跑第 2 步即可。

## Firebase 設定（必做一次）
1. Firebase Console → 專案 `yuanyu-app` → 專案設定 → 新增 Android 應用程式
2. Android 套件名稱填 `com.group15.yuanyu`，其餘可略過
3. 下載 `google-services.json`，放到 `app/google-services.json`（已加入 .gitignore，不會被 commit）
4. Authentication → Sign-in method → 確認「電子郵件/密碼」已啟用
5. 重新執行 `./gradlew installDebug`

## 七個基本元件在哪裡
| 元件 | 檔案 |
|---|---|
| Background Service | `service/StudyTimerService.kt`（前景服務倒數＋通知） |
| Broadcast Receiver | `ui/timer/TimerFragment.kt` 的 `receiver`（接收每秒 TICK 與 FINISHED） |
| Content Provider | `data/provider/StudyRecordProvider.kt`；查詢端 `ui/record/RecordFragment.kt` |
| Text Input | `activity_login.xml`、`fragment_search.xml`、`dialog_feedback.xml` |
| Buttons | 所有頁面 |
| Dropdown (Spinner) | `fragment_timer.xml`（族語、時長）、`dialog_feedback.xml`（回饋類型） |
| Animation | `res/anim/`（Logo 淡入、結果滑入）、`res/animator/button_press.xml`、計時頁圓形進度條 |

## 資料庫（SQLite，`data/db/`）
`favorites`、`search_cache`、`study_sessions`、`page_visits`、`feedback` 共五張表。

## API
- 搜尋：`POST https://35.221.174.29/api/v1/dictionary/key/`，body `{"keyword":"水","tribe":"泰雅"}`
- 全部單字（查詞頁預設列表）：`POST .../api/v1/dictionary/all/`，body `{"tribe":"泰雅","limit":50,"offset":0,"letter":"b"}`，回傳 `total` 與 `available_letters`；查詞頁每次載入 50 筆，捲到底自動載入下一頁，上方字母列可篩選首字母。
- 登入後自動帶 Firebase ID token（`data/api/ApiClient.kt`）。

## 「我的」帳戶頁（`ui/account/`）
與網站共用同一份 Firestore `users/{uid}`（欄位 `name`、`email`、`identity`、`joinDate`、`avatarUrl`…），App 與網站的個人資料互通。
- 顯示頭像／暱稱／Email／Email 驗證狀態；可修改暱稱、身分（學生／教師／其他）並儲存（`data/UserRepository.kt`）。
- 變更密碼（先用目前密碼重新驗證）、未驗證時可重寄驗證信、登入頁「忘記密碼？」寄重設信。
- 登出按鈕在這一頁。
- 選用：頭像上傳走 Cloudinary unsigned upload。在 `local.properties` 加入 `cloudinary.cloudName=...` 與 `cloudinary.uploadPreset=...`（與網站 `.env` 的 `VITE_CLOUDINARY_*` 相同）後重新編譯，「更換頭像」按鈕才會出現；沒設定時只是不顯示這個按鈕。

## 與計畫書的小差異
- 字型：使用 Android 系統內建的黑體／宋體（`sans-serif`／`serif`，中文由系統的 Noto CJK 提供），沒有另外下載 Noto Sans/Serif TC，避免依賴 Google Fonts 網路下載。
