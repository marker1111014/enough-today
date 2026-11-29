# Enough Today（定額與完工日報）

一個以奧利佛・柏克曼（Oliver Burkeman）著作《人生四千個禮拜》（*Four Thousand Weeks*）附錄實用技巧為設計藍本的極簡 Android 應用程式。

> **「早上醒來時，單子上是空的。你沒有欠下一筆生產力債務。」**

## 設計理念與核心功能

1. **定額生產力策略（限制清單 ≤ 10 ＋ 開放清單 ＋ 觀察清單）**
   - 限制清單（Closed List）硬性規定最多只能放 **10 項**任務，滿額時系統會阻擋新增並建議改放「開放清單」。
   - 開放清單（Open List）預設收合隱藏，減少視覺與心理壓迫。
   - 觀察清單（Waiting For）追蹤需配合他人進度的事項，不佔用這 10 格執行額度。
   - 可設定每日工作**時間界線**（如 `08:30 — 17:30`），並選用收工靜音提醒。

2. **按部就班，一次只推一個大計畫**
   - 嚴格限制同時進行最多 **1 個工作主線計畫** 與 **1 個生活主線計畫**。
   - 其餘想做的計畫安穩放在「刻意拖延庫」，待主線完成後再輪替上場。

3. **事前決定讓哪些事砸鍋（策略性不及格契約）**
   - 事先開關選定這幾週刻意放生、不求表現的領域（如「廚房完美整潔」、「高頻率健身」），並設定「循環式失敗」輪替週期（2／4／8／12 週）。

4. **把注意力放在已經完成的事（Done List）**
   - 每天早晨從空白畫布開始累積，完全沒有紅色逾期警告與連勝焦慮。
   - 支援一鍵記錄微小成就（「刷牙洗臉」、「泡一杯咖啡」、「散步 10 分鐘」），或從限制清單勾選直接轉入今日完工。

5. **Android 系統原生態整合**
   - **Jetpack Glance 桌面小工具**：免開啟 App 直接在主畫面檢視限制清單、點擊打勾並看見今日完工累積。
   - **常駐通知列快速輸入（`RemoteInput`）**：下拉通知面板直接記下一件剛完成的小事。
   - **App 內純灰階無趣模式**：一鍵切換為無彩色刺激的墨水工具質感，並可跳轉系統無障礙色彩設定。

## 技術架構

- **UI**：Kotlin + Jetpack Compose + Material 3（暖紙墨水色系＋全局灰階濾鏡）
- **桌面小工具**：Jetpack Glance (`GlanceAppWidget`)
- **本地儲存**：Room Database + Jetpack DataStore Preferences（完全離線、無追蹤與廣告）
- **背景排程**：WorkManager（收工界線提醒） + Notification `RemoteInput`

## 下載與安裝 APK

程式碼推送後，可透過以下兩種方式取得可直接安裝的 `.apk`：
- **GitHub Releases 頁面**：推送 `v*` 標籤（如 `git tag v0.1.0 && git push origin v0.1.0`）或於 GitHub Actions 手動觸發 **Run workflow**，CI 會自動在 **Releases** 頁面附上 `enough-today-<tag>-debug.apk` 供手機直接下載安裝。
- **GitHub Actions Artifacts**：每次推送到 `main` 亦會於該次執行紀錄產生 `enough-today-debug-apk` 壓縮檔。

## 建置與測試

```bash
# 執行單元測試
./gradlew testDebugUnitTest

# 執行 Android Lint 檢查
./gradlew lintDebug

# 編譯 Debug APK
./gradlew assembleDebug
```

產出的 Debug APK 位於 `app/build/outputs/apk/debug/app-debug.apk`。
