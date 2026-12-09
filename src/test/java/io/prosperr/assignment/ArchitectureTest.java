package io.prosperr.assignment;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

/** The layer rules from docs/PROJECT_DOC.md §5, checked on every build. */
class ArchitectureTest {

    private static final String ROOT = "io.prosperr.assignment";
    private static final String DOMAIN = ROOT + ".domain..";
    private static final String STRATEGY = ROOT + ".strategy..";
    private static final String SERVICE = ROOT + ".service..";
    private static final String PERSISTENCE = ROOT + ".persistence..";
    private static final String API = ROOT + ".api..";
    private static final String WEB = ROOT + ".web..";
    private static final String CONFIG = ROOT + ".config..";

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT);

    @Test
    void domainAndStrategiesArePlainJava() {
        noClasses().that().resideInAnyPackage(DOMAIN, STRATEGY)
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..", "jakarta..", PERSISTENCE, SERVICE, API, WEB, CONFIG)
                .check(CLASSES);
    }

    @Test
    void servicesNeverSeeStorageOrHttp() {
        noClasses().that().resideInAPackage(SERVICE)
                .should().dependOnClassesThat().resideInAnyPackage(PERSISTENCE, API, WEB, "jakarta.servlet..")
                .check(CLASSES);
    }

    @Test
    void frontDoorsNeverTouchStorage() {
        noClasses().that().resideInAnyPackage(API, WEB)
                .should().dependOnClassesThat().resideInAPackage(PERSISTENCE)
                .check(CLASSES);
    }

    @Test
    void apiAndWebStayApart() {
        noClasses().that().resideInAPackage(API).should().dependOnClassesThat().resideInAPackage(WEB).check(CLASSES);
        noClasses().that().resideInAPackage(WEB).should().dependOnClassesThat().resideInAPackage(API).check(CLASSES);
    }
}
