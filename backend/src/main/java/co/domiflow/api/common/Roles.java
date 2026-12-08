package co.domiflow.api.common;

import java.util.Set;

/** Role codes stored in {@code app_users.role} and in the {@code roles} table. */
public final class Roles {
  private Roles() {}

  public static final String CLIENTE = "CLIENTE";
  public static final String COMERCIO = "COMERCIO";
  public static final String REPARTIDOR = "REPARTIDOR";
  public static final String ADMINISTRADOR = "ADMINISTRADOR";
  public static final Set<String> ALL = Set.of(CLIENTE, COMERCIO, REPARTIDOR, ADMINISTRADOR);
  /** Regex used by bean validation on request records. */
  public static final String PATTERN = "CLIENTE|COMERCIO|REPARTIDOR|ADMINISTRADOR";
}
