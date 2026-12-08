package co.domiflow.api.common;

import java.util.LinkedHashMap;
import java.util.Map;

/** Builds ordered JSON objects that, unlike {@link Map#of}, accept null values. */
public final class JsonMaps {
  private JsonMaps() {}

  public static Map<String, Object> of(Object... pairs) {
    if (pairs.length % 2 != 0) throw new IllegalArgumentException("JsonMaps.of needs key/value pairs");
    Map<String, Object> result = new LinkedHashMap<>();
    for (int i = 0; i < pairs.length; i += 2) result.put((String) pairs[i], pairs[i + 1]);
    return result;
  }

  public static Map<String, Object> ok() { return of("ok", true); }
}
