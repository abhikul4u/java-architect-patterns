package io.github.abhikul4u.patterns.telling.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import io.github.abhikul4u.patterns.telling.events.PaymentEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.regex.Pattern;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Publishers don't know their listeners; the form's parts don't know each other; events carry
 * no contact or card details. Checked on every build.
 */
class ArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("io.github.abhikul4u.patterns.telling");
    }

    @Test
    void theMessagingPiecesKnowNothingOfTheirUsers() {
        noClasses().that().resideInAnyPackage("..telling.observer..", "..telling.pubsub..", "..telling.events..")
                .should().dependOnClassesThat().resideInAnyPackage("..telling.checkout..", "..telling.mediator..", "..telling.classic..")
                .check(classes);
    }

    @Test
    void theFormsPartsTalkOnlyToTheMediator() {
        String[] parts = {"MethodPicker", "OfferBox", "SaveCardOption", "PayButton"};
        for (String part : parts) {
            String[] others = Arrays.stream(parts).filter(p -> !p.equals(part))
                    .map(p -> "io.github.abhikul4u.patterns.telling.mediator." + p).toArray(String[]::new);
            noClasses().that().haveSimpleName(part)
                    .should().dependOnClassesThat().haveFullyQualifiedName(others[0])
                    .orShould().dependOnClassesThat().haveFullyQualifiedName(others[1])
                    .orShould().dependOnClassesThat().haveFullyQualifiedName(others[2])
                    .orShould().dependOnClassesThat().haveSimpleName("CheckoutForm")
                    .check(classes);
        }
    }

    @Test
    void eventsCarryNoPersonalOrCardData() {
        Pattern forbidden = Pattern.compile("(?i).*(phone|mobile|email|vpa|card|pan|account|name|address).*");
        for (Class<?> type : PaymentEvent.class.getPermittedSubclasses()) {
            for (RecordComponent c : type.getRecordComponents()) {
                assertThat(c.getName()).as(type.getSimpleName() + "." + c.getName()).doesNotMatch(forbidden);
            }
        }
    }
}
