package com.equipo.perf.core;


import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import us.abstracta.jmeter.javadsl.JmeterDsl;
import us.abstracta.jmeter.javadsl.core.listeners.HtmlReporter;
import us.abstracta.jmeter.javadsl.core.listeners.JtlWriter;

/** Reportes de una corrida en target/reports/&lt;Flujo&gt;/&lt;yyyyMMdd-HHmmss&gt;/. */
public final class Reports {

  static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
  static final String JTL_FILE = "resultados.jtl";
  static final String HTML_NAME = "html";
  static final String JMX_FILE = "plan.jmx";

  private final Path dir;

  private Reports(Path dir) {
    this.dir = dir;
  }

  /** Crea el destino de reportes para un flujo con la hora actual. */
  public static Reports forFlow(String flowName) {
    return forFlow(Path.of("target", "reports"), flowName, LocalDateTime.now());
  }

  static Reports forFlow(Path root, String flowName, LocalDateTime now) {
    return new Reports(root.resolve(flowName).resolve(STAMP.format(now)));
  }

  /** Directorio de la corrida. */
  public Path dir() {
    return dir;
  }

  /** Directorio del reporte HTML; JMeter exige que no exista o esté vacío. */
  public Path htmlDir() {
    return dir.resolve(HTML_NAME);
  }

  public Path jtlFile() {
    return dir.resolve(JTL_FILE);
  }

  /** Archivo del plan exportado; solo existe si la corrida se lanzó con -Djmx.export=true. */
  public Path jmxFile() {
    return dir.resolve(JMX_FILE);
  }

  public HtmlReporter htmlReporter() {
    return JmeterDsl.htmlReporter(dir.toString(), HTML_NAME);
  }

  public JtlWriter jtlWriter() {
    return JmeterDsl.jtlWriter(dir.toString(), JTL_FILE);
  }
}
