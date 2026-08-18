plugins {
	java
	id("org.springframework.boot") version "4.1.1-SNAPSHOT"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "io.github.sindhunaydu"
version = "0.0.1-SNAPSHOT"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

repositories {
	mavenCentral()
	maven { url = uri("https://repo.spring.io/snapshot") }
}

extra["springAiVersion"] = "2.0.0"
dependencies {
	implementation("org.springframework.ai:spring-ai-starter-mcp-server")

	implementation("org.apache.maven.resolver:maven-resolver-supplier:1.9.22")
	implementation("org.apache.maven.resolver:maven-resolver-impl:1.9.22")
	implementation("org.apache.maven.resolver:maven-resolver-connector-basic:1.9.22")
	implementation("org.apache.maven.resolver:maven-resolver-transport-http:1.9.22")
	implementation("org.apache.maven:maven-resolver-provider:3.9.9")

	testImplementation("org.springframework.boot:spring-boot-starter-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

dependencyManagement {
	imports {
		mavenBom("org.springframework.ai:spring-ai-bom:${property("springAiVersion")}")
	}
}

tasks.withType<Test> {
	useJUnitPlatform()
}
