plugins {
    java
    id("org.springframework.boot") version "3.5.10"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "vit.fill"
version = "0.0.1-SNAPSHOT"
description = "game-service"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(project(":common-libs"))
    // Spring Web для REST API
    implementation("org.springframework.boot:spring-boot-starter-web")

    // JPA для работы с базой (можно H2 или PostgreSQL)
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")

    // Validation для проверки данных DTO
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // Lombok для удобства с аннотациями @Data, @Builder и т.д.
    compileOnly("org.projectlombok:lombok:1.18.30")
    annotationProcessor("org.projectlombok:lombok:1.18.30")
    testCompileOnly("org.projectlombok:lombok:1.18.30")
    testAnnotationProcessor("org.projectlombok:lombok:1.18.30")

    // Тестирование
    testImplementation("org.springframework.boot:spring-boot-starter-test")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
