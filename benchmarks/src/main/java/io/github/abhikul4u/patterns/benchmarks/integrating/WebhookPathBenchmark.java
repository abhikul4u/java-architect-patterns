package io.github.abhikul4u.patterns.benchmarks.integrating;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;
import io.github.abhikul4u.patterns.integrating.translate.CourierATranslator;
import io.github.abhikul4u.patterns.integrating.translate.CourierBTranslator;
import io.github.abhikul4u.patterns.integrating.translate.CourierCTranslator;
import io.github.abhikul4u.patterns.integrating.translate.Normalizer;
import io.github.abhikul4u.patterns.integrating.validate.EventValidator;
import io.github.abhikul4u.patterns.integrating.webhook.WebhookVerifier;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Claim in post 5: on the webhook path, where does the time go? Checking the HMAC with a cloned or
 * reused Mac, parsing the JSON and translating are each small; creating a new Mac on every request is
 * the avoidable cost. None of it comes close to a database write, which is why the receiver only
 * verifies and stores, and the real work happens later.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class WebhookPathBenchmark {

    private static final String SECRET = "whsec_current";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() { };

    private final byte[] body = ("{\"scan_id\":\"B-77\",\"waybill\":\"WB555\",\"scan_type\":\"OFD\","
            + "\"scan_time\":\"29-12-2026 15:00:00\",\"city\":\"Nagpur\"}").getBytes(StandardCharsets.UTF_8);
    private final Map<String, String> parsed = Map.of("scan_id", "B-77", "waybill", "WB555", "scan_type", "OFD",
            "scan_time", "29-12-2026 15:00:00", "city", "Nagpur");
    private final byte[] key = SECRET.getBytes(StandardCharsets.UTF_8);

    private Mac reused;
    private WebhookVerifier verifier;
    private String header;
    private Normalizer normalizer;
    private EventValidator validator;
    private ShipmentEvent event;

    @Setup
    public void setUp() throws GeneralSecurityException {
        reused = Mac.getInstance("HmacSHA256");
        reused.init(new SecretKeySpec(key, "HmacSHA256"));
        Instant now = Instant.parse("2026-12-29T10:00:00Z");
        verifier = new WebhookVerifier(List.of(SECRET), Duration.ofMinutes(5), Clock.fixed(now, ZoneOffset.UTC));
        header = WebhookVerifier.sign(SECRET, now.getEpochSecond(), body);
        normalizer = new Normalizer(List.of(new CourierATranslator(), new CourierBTranslator(), new CourierCTranslator()));
        validator = new EventValidator(Clock.fixed(now, ZoneOffset.UTC));
        event = normalizer.normalize("courier-b", parsed);
    }

    @Benchmark
    public byte[] hmacNewMacEveryRequest() throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(body);
    }

    @Benchmark
    public byte[] hmacReusedMac() {
        return reused.doFinal(body);
    }

    @Benchmark
    public byte[] hmacClonedMac() throws CloneNotSupportedException {
        return ((Mac) reused.clone()).doFinal(body);     // what WebhookVerifier does: safe on any thread
    }

    @Benchmark
    public WebhookVerifier.Result verifyWholeHeader() {
        return verifier.verify(header, body);
    }

    @Benchmark
    public Map<String, Object> parseJson() {
        return JSON.readValue(body, MAP);
    }

    @Benchmark
    public List<String> validateCanonical() {
        return validator.problems(event);       // Bean Validation with two custom constraints
    }

    @Benchmark
    public ShipmentEvent translateToCanonical() {
        return normalizer.normalize("courier-b", parsed);
    }
}
