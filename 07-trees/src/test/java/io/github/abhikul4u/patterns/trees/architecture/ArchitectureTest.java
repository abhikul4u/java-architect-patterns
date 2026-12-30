package io.github.abhikul4u.patterns.trees.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** The tree knows nothing about the operations, walks, access rules or changes built on it. */
class ArchitectureTest {

    private static final String ROOT = "io.github.abhikul4u.patterns.trees";
    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(ROOT);
    }

    @Test
    void theModelDependsOnNothingElseHere() {
        noClasses().that().resideInAPackage("..trees.model..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "..trees.ops..", "..trees.walk..", "..trees.build..", "..trees.access..", "..trees.change..")
                .check(classes);
    }

    @Test
    void operationsAndWalksOnlyNeedTheModel() {
        noClasses().that().resideInAnyPackage("..trees.ops..", "..trees.walk..")
                .should().dependOnClassesThat().resideInAnyPackage("..trees.build..", "..trees.access..", "..trees.change..")
                .check(classes);
    }

    @Test
    void noCycles() {
        slices().matching(ROOT + ".(*)..").should().beFreeOfCycles().check(classes);
    }
}
