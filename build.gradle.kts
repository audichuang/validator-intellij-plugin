import org.jetbrains.intellij.platform.gradle.TestFrameworkType

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "1.9.24"
    id("org.jetbrains.intellij.platform") version "2.1.0"
}

group = "com.example.validator"
version = "1.0.0"

repositories {
    mavenCentral()
    
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    // IntelliJ Platform Gradle Plugin Dependencies Extension
    intellijPlatform {
        intellijIdeaCommunity("2024.3")
        
        // Bundled plugin dependencies
        bundledPlugin("com.intellij.java")
        
        // Plugin development tools
        pluginVerifier()
        zipSigner()
        instrumentationTools()
        
        // Test framework
        testFramework(TestFrameworkType.Platform)
    }
    
    // External dependencies
    implementation("org.jetbrains:annotations:24.0.0")
    
    // Test dependencies
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.mockito:mockito-core:5.8.0")
}

// Configure Java compilation
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

// Configure Kotlin compilation
kotlin {
    jvmToolchain(17)
}

// IntelliJ Platform Extension
intellijPlatform {
    pluginConfiguration {
        id = "com.example.validator.intellij"
        name = "Validation Inheritance Assistant"
        version = project.version.toString()
        
        description = """
            IntelliJ IDEA support for validation-inheritance framework.
            
            <br/><br/>
            <b>Features:</b>
            <ul>
                <li>🔍 Gutter icons showing inherited validations</li>
                <li>📋 Hover documentation for validation rules</li>
                <li>⚡ Real-time error detection for @FieldEntity</li>
                <li>💡 Code completion for entity field names</li>
                <li>🚀 Quick navigation between DTOs and Entities</li>
                <li>🔧 Quick fixes for common issues</li>
            </ul>
            
            <br/>
            <b>Supported annotations:</b>
            <ul>
                <li>@InheritValidation - Class-level validation inheritance</li>
                <li>@FieldEntity - Field-level custom mapping</li>
            </ul>
        """.trimIndent()
        
        changeNotes = """
            <b>Version 1.0.0</b>
            <ul>
                <li>Initial release</li>
                <li>Support for IntelliJ IDEA 2024.3 及更新版本</li>
                <li>Basic validation inheritance visualization</li>
                <li>Real-time error detection</li>
                <li>Hover documentation</li>
                <li>Code completion</li>
            </ul>
        """.trimIndent()
        
        vendor {
            name = "Validation Framework Team"
            email = "support@example.com"
            url = "https://github.com/audichuang/validation-inheritance"
        }
        
        ideaVersion {
            sinceBuild = "243"
        }
    }
    
    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN").orNull
        channels = listOf("stable")
    }
    
    signing {
        certificateChainFile = file("certificate/chain.crt")
        privateKeyFile = file("certificate/private.pem")
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD").orNull
    }
    
    // Commented out for now - plugin verification
    // pluginVerification {
    //     ides {
    //         recommended()
    //     }
    // }
    
    // Disable building searchable options for faster builds
    buildSearchableOptions = false
}

// Task configuration
tasks {
    wrapper {
        gradleVersion = "8.9"
    }
    
    patchPluginXml {
        sinceBuild.set("243.0")
        // 明確設置 untilBuild 為空，支援所有更新版本
        untilBuild.set(provider { null })
    }
    
    runIde {
        // JVM arguments for running IDE
        jvmArgs(
            "-Xmx2048m",
            "-XX:+UnlockDiagnosticVMOptions",
            "-XX:+IgnoreUnrecognizedVMOptions",
            "--add-opens=java.base/java.lang=ALL-UNNAMED",
            "--add-opens=java.base/java.io=ALL-UNNAMED"
        )
    }
    
    test {
        // Set up test environment
        systemProperty("idea.test.execution.policy", "")
        jvmArgs(
            "-Xmx1024m",
            "--add-opens=java.base/java.lang=ALL-UNNAMED"
        )
    }
    
    signPlugin {
        certificateChainFile.set(file("certificate/chain.crt"))
        privateKeyFile.set(file("certificate/private.pem"))
        password.set(providers.environmentVariable("PRIVATE_KEY_PASSWORD").orNull)
    }
    
    publishPlugin {
        token.set(providers.environmentVariable("PUBLISH_TOKEN").orNull)
    }
}