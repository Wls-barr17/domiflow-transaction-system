package co.domiflow.api.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WompiSignatureTest {
  private static final String EVENTS_SECRET = "test_events_secret";
  private final WompiPaymentService service = new WompiPaymentService(null, new ObjectMapper(), null,
    "sandbox", "pub_test_x", "test_integrity_x", EVENTS_SECRET, "http://localhost:5173");

  private final Map<String, Object> data = Map.of("transaction",
    Map.of("id", "1234-1610641025-49201", "status", "APPROVED", "amount_in_cents", 4490000));

  @Test
  void acceptsValidChecksum() throws Exception {
    assertThat(service.isAuthentic(event("test", checksum("1234-1610641025-49201APPROVED4490000" + "1530291411" + EVENTS_SECRET)), data)).isTrue();
  }

  @Test
  void rejectsTamperedChecksumOrEnvironment() throws Exception {
    String good = checksum("1234-1610641025-49201APPROVED4490000" + "1530291411" + EVENTS_SECRET);
    assertThat(service.isAuthentic(event("test", checksum("tampered")), data)).isFalse();
    assertThat(service.isAuthentic(event("prod", good), data)).isFalse();
    Map<String, Object> changed = Map.of("transaction", Map.of("id", "1234-1610641025-49201", "status", "APPROVED", "amount_in_cents", 1));
    assertThat(service.isAuthentic(event("test", good), changed)).isFalse();
  }

  private static Map<String, Object> event(String environment, String checksum) {
    return Map.of("event", "transaction.updated", "environment", environment, "timestamp", 1530291411,
      "signature", Map.of("properties", List.of("transaction.id", "transaction.status", "transaction.amount_in_cents"), "checksum", checksum));
  }

  private static String checksum(String value) throws Exception {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
  }
}
