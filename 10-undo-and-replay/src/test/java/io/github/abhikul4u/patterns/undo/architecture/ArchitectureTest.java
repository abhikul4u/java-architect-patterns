package io.github.abhikul4u.patterns.undo.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** The ledger knows nothing of approvals; the editor knows nothing of the ledger; the rules do no I/O. */
class ArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.github.abhikul4u.patterns.undo");
    }

    @Test
    void theLedgerDoesNotDependOnApprovals() {
        noClasses().that().resideInAPackage("..undo.ledger..")
                .should().dependOnClassesThat().resideInAnyPackage("..undo.approval..", "..undo.editor..", "..undo.classic..")
                .check(classes);
    }

    @Test
    void theEditorStandsAlone() {
        noClasses().that().resideInAPackage("..undo.editor..")
                .should().dependOnClassesThat().resideInAnyPackage("..undo.ledger..", "..undo.approval..", "..undo.classic..")
                .check(classes);
    }

    @Test
    void theRulesDoNoIo() {
        noClasses().that().resideInAPackage("..undo.ledger..")
                .should().dependOnClassesThat().resideInAnyPackage("java.io..", "java.net..", "java.nio..", "java.sql..")
                .check(classes);
    }
}
