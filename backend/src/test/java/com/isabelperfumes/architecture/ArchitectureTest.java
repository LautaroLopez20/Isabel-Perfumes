package com.isabelperfumes.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

class ArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("com.isabelperfumes");
    }

    @Test
    void noCyclesBetweenFirstLevelPackages() {
        rule(slices().matching("com.isabelperfumes.(*)..").should().beFreeOfCycles());
    }

    @Test
    void commonDoesNotDependOnFeatures() {
        rule(noClasses().that().resideInAPackage("com.isabelperfumes.common..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.isabelperfumes.catalog..",
                        "com.isabelperfumes.media..",
                        "com.isabelperfumes.auth..",
                        "com.isabelperfumes.admin..",
                        "com.isabelperfumes.security..",
                        "com.isabelperfumes.settings..",
                        "com.isabelperfumes.publicapi..",
                        "com.isabelperfumes.transfer..")
                .because("common es la base y no debe conocer ninguna feature"));
    }

    @Test
    void mediaDoesNotDependOnCatalog() {
        rule(noClasses().that().resideInAPackage("com.isabelperfumes.media..")
                .should().dependOnClassesThat().resideInAPackage("com.isabelperfumes.catalog..")
                .because("media es un adaptador técnico puro"));
    }

    @Test
    void securityDoesNotDependOnAdmin() {
        rule(noClasses().that().resideInAPackage("com.isabelperfumes.security..")
                .should().dependOnClassesThat().resideInAPackage("com.isabelperfumes.admin..")
                .because("security depende de auth, no de admin"));
    }

    @Test
    void catalogDoesNotDependOnOuterLayers() {
        rule(noClasses().that().resideInAPackage("com.isabelperfumes.catalog..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.isabelperfumes.publicapi..",
                        "com.isabelperfumes.transfer..",
                        "com.isabelperfumes.auth..",
                        "com.isabelperfumes.admin..",
                        "com.isabelperfumes.security..",
                        "com.isabelperfumes.settings..")
                .because("catalog es el núcleo del dominio y no conoce capas externas"));
    }

    @Test
    void adminDoesNotDependOnOuterLayers() {
        rule(noClasses().that().resideInAPackage("com.isabelperfumes.admin..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "com.isabelperfumes.catalog..",
                        "com.isabelperfumes.security..",
                        "com.isabelperfumes.settings..",
                        "com.isabelperfumes.publicapi..",
                        "com.isabelperfumes.transfer..")
                .because("admin es una hoja del grafo"));
    }

    private static void rule(ArchRule archRule) {
        archRule.check(classes);
    }
}