package io.github.abhikul4u.patterns.connecting.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * The hexagon's rules, checked on every build. Diagrams drift; a failing test doesn't.
 */
class ArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.github.abhikul4u.patterns.connecting");
    }

    @Test
    void theDomainDependsOnNothingOutsideItself() {
        noClasses().that().resideInAPackage("..connecting.core..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..connecting.adapters..", "..connecting.vendor..",
                        "..connecting.checkout..", "..connecting.notify..")
                .because("adapters depend on the core, never the other way round")
                .check(classes);
    }

    @Test
    void onlyBankAdaptersMayTouchVendorSdks() {
        noClasses().that().resideOutsideOfPackages("..connecting.adapters.bank..", "..connecting.vendor..")
                .should().dependOnClassesThat().resideInAPackage("..connecting.vendor..")
                .because("vendor types must not leak past their adapter")
                .check(classes);
    }

    @Test
    void modulesHaveNoCycles() {
        slices().matching("io.github.abhikul4u.patterns.connecting.(*)..")
                .should().beFreeOfCycles()
                .check(classes);
    }
}
