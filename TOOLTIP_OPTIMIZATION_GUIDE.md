# Tooltip 顯示優化指南

## 問題
Gutter Icon 的 Tooltip 顯示延遲太長（預設 1000ms）

## 解決方案

### 方法 1：調整 IntelliJ IDEA 設置（推薦）

#### 選項 A：通過設置界面
1. 打開設置：
   - **macOS**: `IntelliJ IDEA → Preferences` 或 `Cmd + ,`
   - **Windows/Linux**: `File → Settings` 或 `Ctrl + Alt + S`

2. 導航到：`Editor → General → Code Completion`

3. 找到並調整：
   - **Tooltip initial delay (ms)**: 從 `1000` 改為 `200-300`
   - **Tooltip dismiss delay (ms)**: 可以保持預設或調整為 `4000`

#### 選項 B：通過 Registry（更精細控制）
1. 打開 Registry：
   - 按 `Cmd + Shift + A` (macOS) 或 `Ctrl + Shift + A` (Windows/Linux)
   - 輸入 "Registry" 並選擇 "Registry..."

2. 找到並調整以下值：
   ```
   ide.tooltip.initialDelay = 200      (預設: 1000)
   ide.tooltip.initialReshowDelay = 100 (預設: 500)
   ide.tooltip.dismissDelay = 4000     (預設: 4000)
   ```

3. 重啟 IDE 使設置生效

### 方法 2：使用快捷鍵查看

不等待 Tooltip，直接使用快捷鍵：
- **Quick Documentation**: `F1` (macOS) 或 `Ctrl + Q` (Windows/Linux)
- **Quick Definition**: `Cmd + Y` (macOS) 或 `Ctrl + Shift + I` (Windows/Linux)

### 方法 3：編輯器內設置（臨時）

在當前項目中快速調整：
1. 打開 `Help → Edit Custom Properties`
2. 添加：
   ```properties
   ide.tooltip.initialDelay=200
   ```
3. 重啟 IDE

## 推薦設置值

| 設置項 | 預設值 | 推薦值 | 說明 |
|--------|--------|--------|------|
| `ide.tooltip.initialDelay` | 1000ms | **200-300ms** | 首次顯示延遲 |
| `ide.tooltip.initialReshowDelay` | 500ms | **100ms** | 重新顯示延遲 |
| `ide.tooltip.dismissDelay` | 4000ms | **4000ms** | 自動隱藏延遲 |

## 效果對比

### Before (預設)
- 滑鼠懸停 → 等待 1 秒 → 顯示 Tooltip

### After (優化後)
- 滑鼠懸停 → 等待 0.2 秒 → 顯示 Tooltip

## 注意事項

1. **過短的延遲**（< 100ms）可能導致：
   - Tooltip 頻繁彈出，干擾編碼
   - 性能問題（特別是大文件）

2. **建議值 200-300ms** 是平衡點：
   - 足夠快速響應
   - 不會意外觸發

3. **不同場景的建議**：
   - 日常編碼：200-300ms
   - 演示/教學：100-150ms
   - 減少干擾：500-700ms

## 驗證設置

設置完成後，將滑鼠懸停在有 Gutter Icon 的字段上，應該能在 0.2-0.3 秒內看到 Tooltip。

## 其他優化建議

1. **使用鍵盤導航**：
   - `Alt + ↑/↓` 在 Gutter Icons 間跳轉
   - `Enter` 執行導航

2. **Pin Tooltip**：
   - 當 Tooltip 顯示時，按 `Alt` (Windows/Linux) 或 `Option` (macOS) 可以固定 Tooltip

3. **使用 Structure View**：
   - `Cmd + 7` (macOS) 或 `Alt + 7` (Windows/Linux)
   - 可以快速查看所有字段的驗證狀態

---

**最快解決方案**：
```
Registry → ide.tooltip.initialDelay → 200
```

重啟 IDE 即可生效！