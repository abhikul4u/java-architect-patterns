package io.github.abhikul4u.patterns.integrating.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** The anti-corruption layer, enforced: partner formats stop at the translators. */
class ArchitectureTest {

    private static final String ROOT = "io.github.abhikul4u.patterns.integrating";
    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(ROOT);
    }

    @Test
    void theCanonicalModelDependsOnNothingElseHere() {
        classes().that().resideInAPackage("..integrating.canonical..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("..integrating.canonical..", "java..", "jakarta.validation..")
                .check(classes);
    }

    @Test
    void theDomainSeesOnlyCanonicalEvents() {
        noClasses().that().resideInAPackage("..integrating.tracking..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("..integrating.translate..", "..integrating.webhook..",
                        "..integrating.partners..", "..integrating.contract..", "tools.jackson..")
                .because("the domain must not know any partner's format, or how messages arrive")
                .check(classes);
    }

    @Test
    void translatorsDoNotKnowHowMessagesArrive() {
        noClasses().that().resideInAPackage("..integrating.translate..")
                .should().dependOnClassesThat().resideInAnyPackage("..integrating.webhook..", "..integrating.tracking..")
                .check(classes);
    }

    @Test
    void noCycles() {
        slices().matching(ROOT + ".(*)..").should().beFreeOfCycles().check(classes);
    }
}
