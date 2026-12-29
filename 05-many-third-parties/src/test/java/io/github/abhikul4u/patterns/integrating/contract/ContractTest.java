package io.github.abhikul4u.patterns.integrating.contract;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentStatus;
import io.github.abhikul4u.patterns.integrating.translate.CourierATranslator;
import io.github.abhikul4u.patterns.integrating.translate.CourierBTranslator;
import io.github.abhikul4u.patterns.integrating.translate.CourierCTranslator;
import io.github.abhikul4u.patterns.integrating.translate.MessageTranslator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs the partners' published samples against our contracts and our translators. If a partner
 * updates a sample in a way that would break us, this fails in CI, not in production.
 */
class ContractTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    static Stream<Arguments> samples() {
        return Stream.of(
                Arguments.of("courier-a-sample.json", Contracts.COURIER_A, new CourierATranslator()),
                Arguments.of("courier-b-sample.json", Contracts.COURIER_B, new CourierBTranslator()),
                Arguments.of("courier-c-v2-sample.json", Contracts.COURIER_C_V2, new CourierCTranslator()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    void eachPartnerSampleMeetsOurContractAndTranslates(String file, ConsumerContract contract, MessageTranslator translator)
            throws IOException {
        Map<String, Object> sample = read(file);
        assertThat(contract.violations(sample)).isEmpty();
        assertThat(translator.translate(asText(sample)).status()).isEqualTo(ShipmentStatus.DELIVERED);
    }

    @Test
    void aRenamedFieldOrNewStatusIsCaughtByTheContract() {
        Map<String, Object> renamed = Map.of("id", "A-1", "awb_number", "AWB1", "status_code", "7", "ts", "1");
        assertThat(Contracts.COURIER_A.violations(renamed)).containsExactly("missing awb");

        Map<String, Object> newStatus = Map.of("scan_id", "B-1", "waybill", "WB1", "scan_type", "LOST", "scan_time", "x");
        assertThat(Contracts.COURIER_B.violations(newStatus)).containsExactly("unknown scan_type 'LOST'");
    }

    @Test
    void fieldsOutsideTheContractMayChangeFreely() {
        Map<String, Object> extra = new HashMap<>(Map.of("id", "A-1", "awb", "AWB1", "status_code", "7", "ts", "1"));
        extra.put("driver_phone_masked", "98******10");
        assertThat(Contracts.COURIER_A.violations(extra)).isEmpty();
    }

    private static Map<String, Object> read(String file) throws IOException {
        try (InputStream in = ContractTest.class.getResourceAsStream("/contracts/" + file)) {
            assertThat(in).as(file).isNotNull();
            return JSON.readValue(in, new TypeReference<Map<String, Object>>() { });
        }
    }

    private static Map<String, String> asText(Map<String, Object> json) {
        Map<String, String> out = new HashMap<>();
        json.forEach((k, v) -> out.put(k, String.valueOf(v)));
        return out;
    }
}
