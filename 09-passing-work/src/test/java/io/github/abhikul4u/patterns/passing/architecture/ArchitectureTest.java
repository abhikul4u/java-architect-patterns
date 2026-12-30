package io.github.abhikul4u.patterns.passing.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The generic pipeline knows nothing about reconciliation; the chains know nothing about each other. */
class ArchitectureTest {

    private static final String ROOT = "io.github.abhikul4u.patterns.passing";
    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT);
    }

    @Test
    void thePipelineIsGeneric() {
        noClasses().that().resideInAPackage("..passing.pipeline..")
                .should().dependOnClassesThat().resideInAnyPackage("..passing.recon..", "..passing.chain..", "..passing.approval..")
                .check(classes);
    }

    @Test
    void theRiskChainAndTheApprovalRouteAreIndependent() {
        noClasses().that().resideInAPackage("..passing.chain..")
                .should().dependOnClassesThat().resideInAnyPackage("..passing.approval..", "..passing.pipeline..", "..passing.recon..")
                .check(classes);
        noClasses().that().resideInAPackage("..passing.approval..")
                .should().dependOnClassesThat().resideInAnyPackage("..passing.chain..", "..passing.pipeline..", "..passing.recon..")
                .check(classes);
    }

    @Test
    void filtersDoNoIo() {
        noClasses().that().resideInAPackage("..passing.recon..")
                .should().dependOnClassesThat().resideInAnyPackage("java.io..", "java.net..", "java.nio..", "java.sql..")
                .check(classes);
    }
}
