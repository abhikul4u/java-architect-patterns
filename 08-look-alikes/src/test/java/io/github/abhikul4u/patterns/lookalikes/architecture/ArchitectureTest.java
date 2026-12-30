package io.github.abhikul4u.patterns.lookalikes.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** Three look-alike patterns, three independent packages. */
class ArchitectureTest {

    private static final String ROOT = "io.github.abhikul4u.patterns.lookalikes";
    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT);
    }

    @Test
    void pricingPlansDoNoIoAndReadNoClock() {
        noClasses().that().resideInAPackage("..lookalikes.strategy..")
                .should().dependOnClassesThat().resideInAnyPackage("java.io..", "java.net..", "java.nio..", "java.sql..")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("java.time.Clock")
                .check(classes);
    }

    @Test
    void thePackagesAreIndependent() {
        slices().matching(ROOT + ".(*)..").should().notDependOnEachOther().check(classes);
    }
}
