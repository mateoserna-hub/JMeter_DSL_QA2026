package com.equipo.perf.core.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Configuración resuelta de una corrida.
 * Precedencia: -Dclave, luego env/&lt;env&gt;.properties, luego env/default.properties.
 * Ambiente por defecto: local. Perfil por defecto: el de default.properties.
 */
public record EnvConfig(
    String env,
    String baseUrl,
    int users,
    int rampSeconds,
    int holdSeconds,
    long thinkTimeMs,
    long slaP95Ms,
    double slaErrorPct,
    String dataFile,
    LoadProfile profile) {

  public static final String DEFAULT_ENV = "local";

  public static final List<String> REQUIRED_KEYS = List.of(
      "base.url", "users", "ramp.seconds", "hold.seconds", "think.time.ms",
      "sla.p95.ms", "sla.error.pct", "data.file", "profile");

  private static final Pattern ENV_NAME = Pattern.compile("[a-z0-9_-]+");

  /** Carga la configuración con las propiedades del sistema, el classpath y el directorio actual. */
  public static EnvConfig load() {
    Map<String, String> sys = new java.util.HashMap<>();
    System.getProperties().forEach((k, v) -> sys.put(String.valueOf(k), String.valueOf(v)));
    ClassLoader cl = EnvConfig.class.getClassLoader();
    return resolve(sys, name -> cl.getResourceAsStream(name), Path.of("").toAbsolutePath());
  }

  /**
   * Resuelve la configuración sin tocar el estado global.
   *
   * @param sys propiedades -D
   * @param opener abre un recurso por nombre (p. ej. "env/qa.properties"); devuelve null si no existe
   * @param baseDir directorio contra el cual se resuelve data.file si es relativo
   */
  public static EnvConfig resolve(
      Map<String, String> sys, Function<String, InputStream> opener, Path baseDir) {
    String env = valueOrNull(sys.get("env"));
    env = env == null ? DEFAULT_ENV : env.trim();
    if (!ENV_NAME.matcher(env).matches()) {
      throw new IllegalStateException(
          "Ambiente inválido '" + env + "'. Usa minúsculas, dígitos, '-' o '_' (ambiente por defecto: "
              + DEFAULT_ENV + ").");
    }

    Properties defaults = read("env/default.properties", opener, env, "el archivo de valores por defecto");
    Properties envProps = read("env/" + env + ".properties", opener, env, "el archivo del ambiente");

    Map<String, String> values = new java.util.HashMap<>();
    for (String key : REQUIRED_KEYS) {
      String v = valueOrNull(sys.get(key));
      if (v == null) {
        v = valueOrNull(envProps.getProperty(key));
      }
      if (v == null) {
        v = valueOrNull(defaults.getProperty(key));
      }
      if (v == null) {
        throw new IllegalStateException("Falta la clave '" + key + "' para el ambiente '" + env
            + "'. Defínela en env/" + env + ".properties, en env/default.properties o con -D" + key + "=<valor>.");
      }
      values.put(key, v.trim());
    }

    LoadProfile profile;
    try {
      profile = LoadProfile.parse(values.get("profile"));
    } catch (IllegalArgumentException e) {
      throw new IllegalStateException(e.getMessage() + " (ambiente '" + env + "')", e);
    }

    LoadProfile.Load resolved = new LoadProfile.Load(
        positiveInt(values, "users", 1, env),
        positiveInt(values, "ramp.seconds", 1, env),
        positiveInt(values, "hold.seconds", 1, env));
    LoadProfile.Explicit explicit = new LoadProfile.Explicit(
        valueOrNull(sys.get("users")) != null,
        valueOrNull(sys.get("ramp.seconds")) != null,
        valueOrNull(sys.get("hold.seconds")) != null);
    LoadProfile.Load load = profile.apply(resolved, explicit);

    String dataFile = values.get("data.file");
    Path data = baseDir.resolve(dataFile);
    if (!Files.isRegularFile(data)) {
      throw new IllegalStateException("No existe el archivo de datos '" + dataFile + "' (buscado en "
          + data.toAbsolutePath() + ") para el ambiente '" + env + "'. Revisa la clave data.file.");
    }

    return new EnvConfig(
        env,
        values.get("base.url"),
        load.users(),
        load.rampSeconds(),
        load.holdSeconds(),
        positiveLong(values, "think.time.ms", 0, env),
        positiveLong(values, "sla.p95.ms", 1, env),
        percentage(values, "sla.error.pct", env),
        dataFile,
        profile);
  }

  /** Resumen de una línea para el log (no incluye datos sensibles). */
  public String summary() {
    return "env=" + env + " profile=" + profile.id() + " base.url=" + baseUrl + " users=" + users
        + " ramp=" + rampSeconds + "s hold=" + holdSeconds + "s think=" + thinkTimeMs + "ms"
        + " sla.p95=" + slaP95Ms + "ms sla.error=" + slaErrorPct + "% data=" + dataFile;
  }

  private static String valueOrNull(String v) {
    return v == null || v.isBlank() ? null : v;
  }

  private static Properties read(
      String resource, Function<String, InputStream> opener, String env, String what) {
    try (InputStream in = opener.apply(resource)) {
      if (in == null) {
        throw new IllegalStateException("No existe " + what + " '" + resource + "' (ambiente '" + env + "').");
      }
      Properties p = new Properties();
      p.load(in);
      return p;
    } catch (IOException e) {
      throw new UncheckedIOException("No se pudo leer '" + resource + "' (ambiente '" + env + "')", e);
    }
  }

  private static int positiveInt(Map<String, String> v, String key, int min, String env) {
    try {
      int n = Integer.parseInt(v.get(key));
      if (n < min) {
        throw new NumberFormatException();
      }
      return n;
    } catch (NumberFormatException e) {
      throw invalid(key, v.get(key), "un entero >= " + min, env);
    }
  }

  private static long positiveLong(Map<String, String> v, String key, long min, String env) {
    try {
      long n = Long.parseLong(v.get(key));
      if (n < min) {
        throw new NumberFormatException();
      }
      return n;
    } catch (NumberFormatException e) {
      throw invalid(key, v.get(key), "un entero >= " + min, env);
    }
  }

  private static double percentage(Map<String, String> v, String key, String env) {
    try {
      double n = Double.parseDouble(v.get(key));
      if (Double.isNaN(n) || n < 0 || n > 100) {
        throw new NumberFormatException();
      }
      return n;
    } catch (NumberFormatException e) {
      throw invalid(key, v.get(key), "un número entre 0 y 100", env);
    }
  }

  private static IllegalStateException invalid(String key, String value, String expected, String env) {
    return new IllegalStateException(
        "Valor inválido '" + value + "' para la clave '" + key + "' (ambiente '" + env + "'): se esperaba "
            + expected + ".");
  }
}
