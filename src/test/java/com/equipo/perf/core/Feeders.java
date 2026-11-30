package com.equipo.perf.core;

import static us.abstracta.jmeter.javadsl.JmeterDsl.csvDataSet;

import com.equipo.perf.core.config.EnvConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import us.abstracta.jmeter.javadsl.core.configs.DslCsvDataSet;

/** Alimentadores de datos. La primera línea del CSV define los nombres de variable. */
public final class Feeders {

  private Feeders() {}

  /** CSV de la clave data.file; reparte las filas entre los hilos y recicla al llegar al final. */
  public static DslCsvDataSet csv(EnvConfig config) {
    return csvDataSet(config.dataFile());
  }

  /**
   * Advertencia si los hilos resueltos superan las filas de datos del CSV; vacío si alcanzan o si no se puede leer.
   * Solo informa: nunca hace fallar la corrida.
   */
  public static Optional<String> rowWarning(EnvConfig config) {
    return rowWarning(config.users(), Path.of(config.dataFile()));
  }

  static Optional<String> rowWarning(int threads, Path csv) {
    long rows;
    try {
      rows = countRows(csv);
    } catch (IOException e) {
      return Optional.empty();
    }
    if (threads <= rows) {
      return Optional.empty();
    }
    return Optional.of("hay más hilos que filas en el CSV: hilos=" + threads + ", filas=" + rows + " (" + csv
        + "). Las filas se reutilizarán y un mismo usuario puede estar activo en varios hilos a la vez. "
        + "Agrega filas al CSV o confirma que el sistema admite sesiones simultáneas del mismo usuario.");
  }

  /** Filas de datos: líneas no vacías sin contar el encabezado. */
  static long countRows(Path csv) throws IOException {
    try (var lines = Files.lines(csv)) {
      return Math.max(0, lines.filter(l -> !l.isBlank()).count() - 1);
    }
  }
}
