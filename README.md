# Validation Inheritance IntelliJ Plugin

IntelliJ IDEA 插件，為 `validation-inheritance` 框架提供智慧型開發支援。

## 🎯 功能特色

### 1. **Gutter Icons (行號圖標)**
在 DTO 欄位旁顯示視覺化圖標，一眼識別驗證狀態：
- 🟢 **綠色箭頭** - 有繼承的驗證規則
- 🟠 **橙色箭頭** - 有被覆蓋的驗證規則  
- 🔴 **紅色錯誤** - 配置錯誤需要修正

### 2. **Hover Documentation (懸停文檔)**
滑鼠懸停在欄位上時顯示完整驗證資訊：
- 繼承的驗證規則列表
- 被覆蓋的驗證規則
- DTO 特定的驗證規則
- 映射來源資訊

### 3. **Real-time Error Detection (實時錯誤檢測)**
編寫代碼時立即發現錯誤：
- `@FieldEntity` 欄位名稱錯誤
- 類型不匹配警告
- 循環繼承檢測
- 提供 Quick Fix 建議

### 4. **Code Completion (智慧補全)**
在 `@FieldEntity` 註解中提供：
- Entity 欄位名稱自動補全
- 類型相容性提示
- 驗證規則預覽

### 5. **Quick Navigation (快速導航)**
- 點擊圖標跳轉到 Entity 欄位定義
- 雙向導航支援

## 📦 安裝方式

### 從源碼構建

1. **克隆專案**
```bash
git clone https://github.com/audichuang/validation-inheritance.git
cd validation-inheritance/validator-intellij-plugin
```

2. **構建插件**
```bash
./gradlew buildPlugin
```

3. **安裝到 IntelliJ IDEA**
- 打開 IntelliJ IDEA
- 進入 `Settings` → `Plugins` → `⚙️` → `Install Plugin from Disk...`
- 選擇 `build/distributions/validator-intellij-plugin-1.0.0.zip`
- 重啟 IDE

### 開發模式運行

```bash
./gradlew runIde
```
這會啟動一個包含插件的 IntelliJ IDEA 實例用於測試。

## 🔧 系統需求

- IntelliJ IDEA 2025.1 或更高版本
- Java 17+
- 安裝 `validation-inheritance` 框架依賴

## 💡 使用範例

### 基本使用

```java
// Entity 定義
@Entity
public class User {
    @Size(min = 3, max = 50)
    @Pattern(regexp = "^[a-zA-Z0-9_]+$")
    private String username;
    
    @Email
    private String email;
}

// DTO with plugin support
@InheritValidation(entity = User.class)
public class UserDto {
    @NotNull
    private String username;  // 🟢 圖標顯示繼承 @Size, @Pattern
    
    @NotNull
    @Size(max = 200)  // ⚡ 圖標顯示覆蓋了 Entity 的 @Size
    private String email;
}
```

### 使用 @FieldEntity

```java
@InheritValidation(entity = Order.class)
public class OrderDto {
    // 輸入 field=" 時會自動補全 Customer 的欄位名稱
    @FieldEntity(value = Customer.class, field = "customerName")
    private String name;  // 實時檢查欄位是否存在
}
```

## 🛠️ 開發指南

### 專案結構

```
validator-intellij-plugin/
├── src/main/java/
│   └── com/example/validator/plugin/
│       ├── providers/       # 核心功能提供者
│       ├── annotators/      # 實時錯誤檢測
│       ├── utils/          # 工具類
│       ├── intentions/     # Quick Fix 實現
│       └── icons/          # 圖標資源
└── src/main/resources/
    └── META-INF/
        └── plugin.xml      # 插件配置
```

### 主要組件

- **ValidationAnalyzer** - 核心分析引擎
- **ValidationLineMarkerProvider** - Gutter 圖標提供者
- **ValidationDocumentationTargetProvider** - 懸停文檔
- **FieldEntityAnnotator** - 實時錯誤檢測
- **ValidationCompletionContributor** - 代碼補全

## 🐛 問題回報

如果遇到問題，請在 [GitHub Issues](https://github.com/audichuang/validation-inheritance/issues) 回報。

## 📄 授權

Apache License 2.0

## 👨‍💻 作者

Validation Framework Team

---

## 🚀 未來計劃

- [ ] 支援更多 Jakarta Validation 註解
- [ ] 批量重構工具
- [ ] 驗證規則衝突檢測
- [ ] 專案級驗證報告生成
- [ ] 支援 Kotlin
- [ ] 整合測試生成工具