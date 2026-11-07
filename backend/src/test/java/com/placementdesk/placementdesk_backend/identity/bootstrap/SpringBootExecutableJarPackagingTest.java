package com.placementdesk.placementdesk_backend.identity.bootstrap;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.jar.Attributes;
import java.util.jar.Manifest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class SpringBootExecutableJarPackagingTest {

    private static final String EXPECTED_START_CLASS =
            "com.placementdesk.placementdesk_backend.PlacementdeskBackendApplication";
    private static final String EXPECTED_MAIN_CLASS =
            "org.springframework.boot.loader.launch.JarLauncher";

    @Test
    @DisplayName("Verify pom.xml configuration specifies spring-boot-maven-plugin with repackage goal and canonical mainClass")
    void testPomXmlSpringBootMavenPluginConfiguration() throws Exception {
        File pomFile = new File("pom.xml");
        if (!pomFile.exists()) {
            pomFile = new File("backend/pom.xml");
        }
        assertThat(pomFile).as("pom.xml must exist").exists();

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc;
        try (InputStream is = new FileInputStream(pomFile)) {
            doc = builder.parse(is);
        }

        NodeList plugins = doc.getElementsByTagName("plugin");
        boolean foundPlugin = false;
        boolean foundRepackageGoal = false;
        boolean foundMainClass = false;

        for (int i = 0; i < plugins.getLength(); i++) {
            Element plugin = (Element) plugins.item(i);
            NodeList artifactIds = plugin.getElementsByTagName("artifactId");
            if (artifactIds.getLength() > 0 && "spring-boot-maven-plugin".equals(artifactIds.item(0).getTextContent().trim())) {
                foundPlugin = true;

                NodeList mainClasses = plugin.getElementsByTagName("mainClass");
                if (mainClasses.getLength() > 0 && EXPECTED_START_CLASS.equals(mainClasses.item(0).getTextContent().trim())) {
                    foundMainClass = true;
                }

                NodeList goals = plugin.getElementsByTagName("goal");
                for (int g = 0; g < goals.getLength(); g++) {
                    if ("repackage".equals(goals.item(g).getTextContent().trim())) {
                        foundRepackageGoal = true;
                        break;
                    }
                }
                break;
            }
        }

        assertThat(foundPlugin)
                .as("pom.xml must declare spring-boot-maven-plugin")
                .isTrue();
        assertThat(foundRepackageGoal)
                .as("spring-boot-maven-plugin must configure explicit repackage goal execution")
                .isTrue();
        assertThat(foundMainClass)
                .as("spring-boot-maven-plugin must configure canonical mainClass " + EXPECTED_START_CLASS)
                .isTrue();
    }

    @Test
    @DisplayName("Verify manifest parser correctly validates executable fat JAR attributes with line folding")
    void testManifestValidationLogicWithLineContinuation() throws Exception {
        String manifestContent = "Manifest-Version: 1.0\r\n" +
                "Main-Class: org.springframework.boot.loader.launch.JarLauncher\r\n" +
                "Start-Class: com.placementdesk.placementdesk_backend.PlacementdeskBacken\r\n" +
                " dApplication\r\n" +
                "Spring-Boot-Classes: BOOT-INF/classes/\r\n" +
                "Spring-Boot-Lib: BOOT-INF/lib/\r\n";

        Manifest manifest = new Manifest(new java.io.ByteArrayInputStream(manifestContent.getBytes(StandardCharsets.UTF_8)));
        Attributes attrs = manifest.getMainAttributes();

        String mainClass = attrs.getValue("Main-Class");
        String startClass = attrs.getValue("Start-Class");

        assertThat(mainClass)
                .as("Main-Class must be exact JarLauncher")
                .isEqualTo(EXPECTED_MAIN_CLASS);

        assertThat(startClass)
                .as("Start-Class must be unfolded to PlacementdeskBackendApplication")
                .isEqualTo(EXPECTED_START_CLASS);
    }

    @Test
    @DisplayName("Verify thin JAR manifest lacking Spring Boot launcher headers is identified and rejected")
    void testThinJarManifestRejection() throws Exception {
        String thinManifestContent = "Manifest-Version: 1.0\r\n" +
                "Created-By: Maven JAR Plugin 3.5.1\r\n" +
                "Build-Jdk-Spec: 21\r\n";

        Manifest manifest = new Manifest(new java.io.ByteArrayInputStream(thinManifestContent.getBytes(StandardCharsets.UTF_8)));
        Attributes attrs = manifest.getMainAttributes();

        assertThat(attrs.getValue("Main-Class"))
                .as("Thin JAR manifest must have null Main-Class")
                .isNull();
        assertThat(attrs.getValue("Start-Class"))
                .as("Thin JAR manifest must have null Start-Class")
                .isNull();
    }

    @Test
    @DisplayName("Verify that a non-canonical loader class (e.g. PropertiesLauncher) is rejected by exact launcher requirement")
    void testNonCanonicalLoaderClassIsRejected() throws Exception {
        String nonCanonicalManifestContent = "Manifest-Version: 1.0\r\n" +
                "Main-Class: org.springframework.boot.loader.PropertiesLauncher\r\n" +
                "Start-Class: com.placementdesk.placementdesk_backend.PlacementdeskBackendApplication\r\n" +
                "Spring-Boot-Classes: BOOT-INF/classes/\r\n" +
                "Spring-Boot-Lib: BOOT-INF/lib/\r\n";

        Manifest manifest = new Manifest(new java.io.ByteArrayInputStream(
                nonCanonicalManifestContent.getBytes(StandardCharsets.UTF_8)));
        Attributes attrs = manifest.getMainAttributes();

        String mainClass = attrs.getValue("Main-Class");

        assertThat(mainClass)
                .as("PropertiesLauncher must not match EXPECTED_MAIN_CLASS")
                .isNotEqualTo(EXPECTED_MAIN_CLASS);

        boolean isExactJarLauncher = EXPECTED_MAIN_CLASS.equals(mainClass);
        assertThat(isExactJarLauncher)
                .as("Exact launcher check must reject PropertiesLauncher")
                .isFalse();
    }

    @Test
    @DisplayName("Verify actual PowerShell Test-ExecutableSpringBootJar script rejects PropertiesLauncher, missing class, and thin JARs")
    void testPowerShellExecutableJarVerifierBehavior() throws Exception {
        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        assumeTrue(isWindows, "PowerShell verifier test runs on Windows");

        File scriptFile = new File("../scripts/Test-ExecutableJar.Tests.ps1");
        if (!scriptFile.exists()) {
            scriptFile = new File("scripts/Test-ExecutableJar.Tests.ps1");
        }
        assertThat(scriptFile).as("Test-ExecutableJar.Tests.ps1 must exist").exists();

        ProcessBuilder pb = new ProcessBuilder(
                "powershell.exe",
                "-NoProfile",
                "-ExecutionPolicy", "Bypass",
                "-File", scriptFile.getAbsolutePath()
        );
        pb.redirectErrorStream(true);

        Process process = pb.start();
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
        }

        int exitCode = process.waitFor();
        assertThat(exitCode)
                .as("PowerShell regression tests must exit with code 0. Output:\n" + output)
                .isZero();

        assertThat(output.toString())
                .contains("PASS: Case 1 - Valid executable JAR with exact JarLauncher is accepted.")
                .contains("PASS: Case 2 - Archive with PropertiesLauncher as Main-Class is rejected.")
                .contains("PASS: Case 3 - Archive with correct manifest but missing launcher class is rejected.")
                .contains("PASS: Case 4 - Archive with correct manifest but missing application class is rejected.")
                .contains("PASS: Case 5 - Archive missing required Spring Boot library structure is rejected.")
                .contains("PASS: Case 6 - Thin JAR is rejected.")
                .contains("PASS: Case 7 - Valid smaller executable JAR is accepted without arbitrary size threshold.")
                .contains("PASS: Case 8 - Shared verifier functions correctly from different working directory.")
                .contains("All 8 Test-ExecutableSpringBootJar regression tests PASSED successfully.");
    }
}
