# Quick Start Guide - Validation Inheritance IntelliJ Plugin

## 🚀 快速開始

### 系統需求
- IntelliJ IDEA 2024.3 或更高版本
- Java 17+
- Gradle 8.9+

### 構建插件

1. **克隆專案**
```bash
git clone https://github.com/audichuang/validation-inheritance.git
cd validation-inheritance/validator-intellij-plugin
```

2. **構建插件**
```bash
./gradlew clean buildPlugin
```

3. **運行測試**
```bash
./gradlew test
```

4. **在 IDE 中測試插件**
```bash
./gradlew runIde
```

### 安裝插件

#### 方法 1：從本地安裝
1. 構建插件後，在 `build/distributions/` 找到 `validator-intellij-plugin-1.0.0.zip`
2. 打開 IntelliJ IDEA
3. `Settings/Preferences` → `Plugins` → `⚙️` → `Install Plugin from Disk...`
4. 選擇 zip 文件
5. 重啟 IDE

#### 方法 2：開發模式
```bash
./gradlew runIde
```
這會啟動一個包含插件的 IntelliJ IDEA 實例。

### 使用插件

1. **創建 Entity**
```java
@Entity
public class User {
    @Size(min = 3, max = 50)
    @Pattern(regexp = "^[a-zA-Z0-9_]+$")
    private String username;
    
    @Email
    private String email;
}
```

2. **創建 DTO**
```java
@InheritValidation(entity = User.class)
public class UserDto {
    @NotNull
    private String username;  // 左側會顯示綠色圖標
    
    private String email;  // 繼承 @Email 驗證
}
```

3. **功能體驗**
- 🔍 **Gutter Icons**: 在欄位左側顯示驗證狀態
- 📋 **Hover**: 滑鼠懸停查看完整驗證規則
- ⚡ **錯誤檢測**: 即時發現配置錯誤
- 💡 **代碼補全**: 輸入 `field="` 自動提示

### 開發調試

1. **啟用調試日誌**
```bash
./gradlew runIde --debug-jvm
```

2. **查看插件日誌**
在 IDE 中：`Help` → `Show Log in Explorer/Finder`

3. **重新載入插件**
在測試 IDE 中：`File` → `Invalidate Caches and Restart`

### 常見問題

**Q: 插件沒有顯示圖標**
A: 確保 DTO 類有 `@InheritValidation` 註解

**Q: 代碼補全不工作**
A: 檢查是否正確配置了 Entity 類路徑

**Q: 構建失敗**
A: 確保使用 Java 17+ 和 Gradle 8.9+

### 開發資源

- [IntelliJ Platform SDK](https://plugins.jetbrains.com/docs/intellij/)
- [插件開發論壇](https://intellij-support.jetbrains.com/hc/en-us/community/topics/200366979-IntelliJ-IDEA-Open-API-and-Plugin-Development)
- [源碼倉庫](https://github.com/audichuang/validation-inheritance)

### 聯繫支援

如有問題，請在 [GitHub Issues](https://github.com/audichuang/validation-inheritance/issues) 提交。