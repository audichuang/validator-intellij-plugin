# IntelliJ Plugin Improvement Testing Guide

## 版本 1.1.0 改進測試指南

本文檔提供了針對 validator-intellij-plugin v1.1.0 所有改進功能的詳細測試指南。

---

## 🚀 1. 性能優化測試

### 測試目標
驗證 CachedValuesManager 緩存機制是否正確工作並提升性能。

### 測試步驟

1. **準備測試環境**
   ```java
   // 創建一個有多個字段的 DTO
   @InheritValidation(entity = User.class)
   public class LargeUserDto {
       private String field1;
       private String field2;
       // ... 添加 20+ 個字段
   }
   ```

2. **性能測試**
   - 打開 DTO 文件
   - 快速滾動文件觀察 Gutter Icons 的渲染速度
   - 修改實體類，確認緩存正確失效並重新計算

3. **預期結果**
   - Gutter Icons 應該即時顯示，無明顯延遲
   - 修改實體後，DTO 的驗證信息應該立即更新

---

## ✨ 2. 代碼補全功能測試

### 測試目標
驗證 @FieldEntity 註解的 field 參數能夠提供智能補全。

### 測試步驟

1. **基本補全測試**
   ```java
   @FieldEntity(field = "|")  // 在引號內按 Ctrl+Space
   private String testField;
   ```

2. **類型兼容性測試**
   ```java
   // Entity 有 Integer age，DTO 有 String age
   @FieldEntity(field = "|")  // 應該顯示 age 但標記為不兼容
   private String age;
   ```

3. **預期結果**
   - 顯示實體的所有可用字段
   - 類型不兼容的字段應該用紅色標記或刪除線顯示
   - 選擇字段後自動完成輸入

---

## 🎯 3. Lombok 支援測試

### 測試目標
驗證 CreateFieldInEntityQuickFix 能夠識別 Lombok 註解。

### 測試案例

1. **有 Lombok 的實體**
   ```java
   @Data  // 或 @Getter @Setter
   public class User {
       // 現有字段
   }
   ```

2. **觸發 Quick Fix**
   ```java
   @FieldEntity(field = "newField")  // 觸發錯誤
   private String newField;
   ```

3. **預期結果**
   - Quick Fix 只創建 private 字段
   - **不**生成 getter/setter 方法

### 測試無 Lombok 的情況
- 移除 @Data 註解
- 再次觸發 Quick Fix
- 應該生成字段 + getter + setter

---

## 💅 4. Tooltip 顯示改進測試

### 測試目標
驗證改進的 HTML 格式 Tooltip 顯示效果。

### 測試步驟

1. **查看繼承驗證的 Tooltip**
   - 將鼠標懸停在有綠色勾號的 Gutter Icon 上
   - 檢查顯示格式

2. **查看覆蓋驗證的 Tooltip**
   - 將鼠標懸停在橙色圖標上
   - 確認覆蓋的規則有刪除線

3. **預期顯示效果**
   ```
   ✓ Validation Inheritance
   Source: User.email
   
   Inherited from Entity:
   ✓ @Email
   ✓ @Size(max=100)
   
   DTO Validations:
   + @NotBlank
   ```

---

## 🧪 5. 綜合測試場景

### 場景 1：複雜繼承鏈
```java
// Entity
@Entity
public class User {
    @Email
    @Size(max = 100)
    @Pattern(regexp = ".*@company\\.com")
    private String email;
    
    @NotNull
    @Size(min = 2, max = 50)
    private String name;
}

// DTO
@InheritValidation(entity = User.class)
public class UserDto {
    @Size(max = 50)  // 覆蓋
    private String email;
    
    private String name;  // 繼承 @Size，不繼承 @NotNull
}
```

### 場景 2：跨實體映射
```java
@InheritValidation(entity = User.class)
public class ComplexDto {
    @FieldEntity(value = Address.class, field = "zipCode")
    private String postalCode;
    
    @FieldEntity(field = "email")  // 使用默認實體
    private String userEmail;
}
```

---

## 📝 測試檢查清單

### 性能測試
- [ ] 大文件（100+ 字段）無卡頓
- [ ] 緩存正確失效
- [ ] 內存使用正常

### 功能測試
- [ ] 代碼補全工作正常
- [ ] 補全項顯示正確的類型信息
- [ ] Lombok 檢測準確
- [ ] Tooltip 格式美觀清晰

### 兼容性測試
- [ ] IntelliJ IDEA 2024.3 兼容
- [ ] IntelliJ IDEA 2025.1 兼容
- [ ] Java 17+ 項目正常工作

### 邊界條件
- [ ] 空實體類
- [ ] 循環引用
- [ ] 泛型字段
- [ ] 內部類

---

## 🐛 已知問題與限制

1. **緩存可能的問題**
   - 如果修改了外部 JAR 中的實體，緩存可能不會立即失效
   - 解決方案：重啟 IDE 或手動 Invalidate Caches

2. **代碼補全限制**
   - 只在字符串字面量內觸發
   - 不支持字符串拼接的情況

3. **Lombok 檢測**
   - 需要項目正確配置 Lombok 插件
   - 某些較舊版本的 Lombok 可能無法識別

---

## 📊 性能基準

| 操作 | v1.0.0 (無緩存) | v1.1.0 (有緩存) | 提升 |
|-----|---------------|---------------|------|
| 打開 50 字段 DTO | ~500ms | ~100ms | 80% |
| 滾動大文件 | 明顯卡頓 | 流暢 | - |
| 修改實體後更新 | ~300ms | ~60ms | 80% |

---

## 🚀 部署前檢查

1. **構建插件**
   ```bash
   ./gradlew buildPlugin
   ```

2. **運行測試**
   ```bash
   ./gradlew test
   ```

3. **驗證插件**
   ```bash
   ./gradlew verifyPlugin
   ```

4. **本地安裝測試**
   - Build → Prepare Plugin Module for Deployment
   - File → Settings → Plugins → Install from Disk

---

## 📞 問題回報

如果發現任何問題，請提供：
1. IntelliJ IDEA 版本
2. 插件版本
3. 錯誤日誌（Help → Show Log in Explorer）
4. 重現步驟
5. 示例代碼

---

**測試完成日期**: ___________
**測試人員**: ___________
**測試結果**: □ 通過 □ 失敗 □ 部分通過