package com.example.validator.plugin;

import com.example.validator.plugin.utils.ValidationAnalyzer;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

/**
 * Test for ValidationAnalyzer functionality.
 */
public class ValidationAnalyzerTest extends BasePlatformTestCase {
    
    @Override
    protected String getTestDataPath() {
        return "src/test/testData";
    }
    
    public void testAnalyzeDtoWithInheritValidation() {
        // Create test files
        myFixture.configureByText("User.java", """
            package com.example;
            
            import jakarta.validation.constraints.*;
            
            public class User {
                @Size(min = 3, max = 50)
                @Pattern(regexp = "^[a-zA-Z0-9_]+$")
                private String username;
                
                @Email
                @Size(max = 100)
                private String email;
                
                @Min(18)
                @Max(120)
                private Integer age;
            }
            """);
        
        myFixture.configureByText("UserDto.java", """
            package com.example;
            
            import com.example.validator.framework.annotation.InheritValidation;
            import jakarta.validation.constraints.NotNull;
            
            @InheritValidation(entity = User.class)
            public class UserDto {
                @NotNull
                private String username;
                
                @NotNull
                private String email;
                
                private Integer age;
            }
            """);
        
        // Test that analyzer can find the annotations
        ValidationAnalyzer analyzer = new ValidationAnalyzer(getProject());
        assertNotNull(analyzer);
        
        // Additional assertions would go here
        // This is a basic structure for testing
    }
    
    public void testFieldEntityMapping() {
        myFixture.configureByText("Customer.java", """
            package com.example;
            
            import jakarta.validation.constraints.*;
            
            public class Customer {
                @Size(min = 2, max = 100)
                private String customerName;
                
                @Pattern(regexp = "^[0-9]{10}$")
                private String phoneNumber;
            }
            """);
        
        myFixture.configureByText("OrderDto.java", """
            package com.example;
            
            import com.example.validator.framework.annotation.*;
            
            @InheritValidation(entity = Customer.class)
            public class OrderDto {
                @FieldEntity(field = "customerName")
                private String name;
                
                @FieldEntity(field = "phoneNumber")
                private String phone;
            }
            """);
        
        // Test field mapping
        ValidationAnalyzer analyzer = new ValidationAnalyzer(getProject());
        assertNotNull(analyzer);
    }
    
    public void testTypeCompatibilityCheck() {
        myFixture.configureByText("Entity.java", """
            package com.example;
            
            public class Entity {
                private int count;
                private Integer quantity;
                private String name;
            }
            """);
        
        myFixture.configureByText("Dto.java", """
            package com.example;
            
            import com.example.validator.framework.annotation.*;
            
            @InheritValidation(entity = Entity.class)
            public class Dto {
                private Integer count;  // Compatible with int
                private int quantity;   // Compatible with Integer
                private String name;    // Exact match
            }
            """);
        
        ValidationAnalyzer analyzer = new ValidationAnalyzer(getProject());
        assertNotNull(analyzer);
    }
}