package com.placementdesk.placementdesk_backend.identity.bootstrap;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

import static org.assertj.core.api.Assertions.assertThat;

class SpringBootExecutableJarPackagingIT {

    private static final String EXPECTED_START_CLASS =
            "com.placementdesk.placementdesk_backend.PlacementdeskBackendApplication";
    private static final String EXPECTED_MAIN_CLASS =
            "org.springframework.boot.loader.launch.JarLauncher";

    @Test
    @DisplayName("Verify Spring Boot repackaged fat JAR output in integration-test lifecycle phase")
    void testExecutableJarStructureAndManifestPostPackage() throws IOException {
        Path targetJarPath = Paths.get("target", "placementdesk-backend-0.0.1-SNAPSHOT.jar");
        File jarFile = targetJarPath.toFile();

        // Must exist during post-package integration test phase
        assertThat(jarFile)
                .as("Executable JAR must exist at target path following package phase")
                .exists();

        // Must be larger than 10MB (fat JAR containing all dependencies)
        assertThat(jarFile.length())
                .as("Executable JAR size must exceed 10MB (indicates complete fat JAR)")
                .isGreaterThan(10_000_000L);

        // Verify JAR is fresh: not older than compiled classes
        File classesDir = Paths.get("target", "classes").toFile();
        if (classesDir.exists()) {
            assertThat(jarFile.lastModified())
                    .as("Executable JAR timestamp must not predate compiled classes")
                    .isGreaterThanOrEqualTo(classesDir.lastModified() - 5000);
        }

        try (JarFile jar = new JarFile(jarFile)) {
            Manifest manifest = jar.getManifest();
            assertThat(manifest).as("Manifest must be present").isNotNull();

            Attributes mainAttrs = manifest.getMainAttributes();
            String mainClass = mainAttrs.getValue("Main-Class");
            String startClass = mainAttrs.getValue("Start-Class");

            assertThat(mainClass)
                    .as("Main-Class attribute must be Spring Boot JarLauncher")
                    .isEqualTo(EXPECTED_MAIN_CLASS);

            assertThat(startClass)
                    .as("Start-Class attribute must point to PlacementdeskBackendApplication")
                    .isEqualTo(EXPECTED_START_CLASS);

            // Launcher class entry
            String launcherEntryPath = EXPECTED_MAIN_CLASS.replace('.', '/') + ".class";
            assertThat(jar.getJarEntry(launcherEntryPath))
                    .as("Launcher class entry must exist in archive: " + launcherEntryPath)
                    .isNotNull();

            // Application entry point in BOOT-INF/classes/
            String appEntryPath = "BOOT-INF/classes/" + EXPECTED_START_CLASS.replace('.', '/') + ".class";
            assertThat(jar.getJarEntry(appEntryPath))
                    .as("Application class entry must exist in archive: " + appEntryPath)
                    .isNotNull();

            // Dependencies in BOOT-INF/lib/
            boolean hasNestedLibs = jar.stream()
                    .map(JarEntry::getName)
                    .anyMatch(name -> name.startsWith("BOOT-INF/lib/") && name.endsWith(".jar"));
            assertThat(hasNestedLibs)
                    .as("JAR must contain nested dependency JARs under BOOT-INF/lib/")
                    .isTrue();
        }
    }
}

