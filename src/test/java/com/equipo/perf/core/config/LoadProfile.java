package com.equipo.perf.core.config;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/** Perfil de carga que se aplica sobre la configuración ya resuelta. */
public enum LoadProfile {
  SMOKE,
  LOAD,
  STRESS;

  /** Multiplicador de usuarios del perfil stress. */
  public static final int STRESS_FACTOR = 3;

  /** Usuarios, rampa y sostenimiento de una carga. */
  public record Load(int users, int rampSeconds, int holdSeconds) {}

  /** Indica qué valores llegaron explícitos por -D y por tanto no se tocan. */
  public record Explicit(boolean users, boolean ramp, boolean hold) {
    public static final Explicit NONE = new Explicit(false, false, false);
  }

  /** Convierte el texto del perfil; si no existe, el error lista los válidos. */
  public static LoadProfile parse(String text) {
    String normalized = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    for (LoadProfile p : values()) {
      if (p.id().equals(normalized)) {
        return p;
      }
    }
    throw new IllegalArgumentException("Perfil desconocido '" + text + "'. Perfiles válidos: " + validIds());
  }

  public static String validIds() {
    return Arrays.stream(values()).map(LoadProfile::id).collect(Collectors.joining(", "));
  }

  public String id() {
    return name().toLowerCase(Locale.ROOT);
  }

  /** Aplica el perfil. Un valor explícito se devuelve tal cual, sin multiplicar ni reemplazar. */
  public Load apply(Load resolved, Explicit explicit) {
    return switch (this) {
      case SMOKE -> new Load(
          explicit.users() ? resolved.users() : 1,
          explicit.ramp() ? resolved.rampSeconds() : 1,
          explicit.hold() ? resolved.holdSeconds() : 30);
      case LOAD -> resolved;
      case STRESS -> new Load(
          explicit.users() ? resolved.users() : resolved.users() * STRESS_FACTOR,
          resolved.rampSeconds(),
          resolved.holdSeconds());
    };
  }
}
