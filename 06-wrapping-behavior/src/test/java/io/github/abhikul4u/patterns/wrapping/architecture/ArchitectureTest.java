package io.github.abhikul4u.patterns.wrapping.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** The service knows nothing about the things wrapped around it. That is the whole point. */
class ArchitectureTest {

    private static final String ROOT = "io.github.abhikul4u.patterns.wrapping";
    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT);
    }

    @Test
    void theCoreDoesNotKnowItsWrappers() {
        noClasses().that().resideInAPackage("..wrapping.core..")
                .should().dependOnClassesThat().resideInAnyPackage("..wrapping.decorate..", "..wrapping.intercept..")
                .check(classes);
    }

    @Test
    void noCycles() {
        slices().matching(ROOT + ".(*)..").should().beFreeOfCycles().check(classes);
    }
}
