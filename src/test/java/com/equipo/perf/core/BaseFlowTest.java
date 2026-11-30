package com.equipo.perf.core;

import static us.abstracta.jmeter.javadsl.JmeterDsl.httpDefaults;
import static us.abstracta.jmeter.javadsl.JmeterDsl.testPlan;
import static us.abstracta.jmeter.javadsl.JmeterDsl.threadGroup;
import static us.abstracta.jmeter.javadsl.JmeterDsl.threadPause;

import com.equipo.perf.core.config.EnvConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import us.abstracta.jmeter.javadsl.core.DslTestPlan;
import us.abstracta.jmeter.javadsl.core.DslTestPlan.TestPlanChild;
import us.abstracta.jmeter.javadsl.core.TestPlanStats;
import us.abstracta.jmeter.javadsl.core.stats.StatsSummary;
import us.abstracta.jmeter.javadsl.core.threadgroups.BaseThreadGroup.ThreadGroupChild;

/**
 * Plantilla de flujo: arma el plan, lo ejecuta, registra el resumen y valida el SLA.
 * La configuración se resuelve al construir la clase, antes de que arranque la carga.
 */
public abstract class BaseFlowTest {

  private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
  private static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(10);

  /** Propiedad -D que activa la exportación del plan a JMX (por defecto, desactivada). */
  static final String JMX_EXPORT_PROPERTY = "jmx.export";

  protected final EnvConfig config = EnvConfig.load();

  /** Pasos previos a los del flujo. Vacío por defecto; las subclases lo sobrescriben. */
  protected List<ThreadGroupChild> prelude() {
    return List.of();
  }

  /** Ejecuta prelude + pasos con pausa entre pasos (no después del último) y valida el SLA. */
  protected final TestPlanStats run(ThreadGroupChild... steps) {
    Reports reports = Reports.forFlow(getClass().getSimpleName());
    List<ThreadGroupChild> all = new ArrayList<>(prelude());
    all.addAll(List.of(steps));

    System.out.println("[perf] " + config.summary());
    Feeders.rowWarning(config).ifPresent(w -> System.out.println("[perf] ADVERTENCIA: " + w));
    System.out.println("[perf] reportes en " + reports.dir());

    List<ThreadGroupChild> pasos = withThinkTime(all);
    DslTestPlan plan = buildPlan(pasos, reports);

    String jmxValue = System.getProperty(JMX_EXPORT_PROPERTY);
    jmxWarning(jmxValue).ifPresent(w -> System.out.println("[perf] ADVERTENCIA: " + w));
    if (jmxRequested(jmxValue)) {
      exportJmx(buildPlan(pasos, null), reports, true)
          .ifPresent(f -> System.out.println("[perf] plan exportado a " + f + " (sin listeners de reporte)"));
    }

    TestPlanStats stats;
    try {
      stats = plan.run();
    } catch (IOException e) {
      throw new UncheckedIOException("Falló la ejecución del plan (ambiente '" + config.env() + "')", e);
    }

    System.out.println("[perf] " + summarize(stats));
    assertSla(stats);
    return stats;
  }

  /** Falla si el p95 o el porcentaje de error de stats.overall() superan los umbrales. */
  protected void assertSla(TestPlanStats stats) {
    StatsSummary overall = stats.overall();
    long p95 = overall.sampleTime().perc95().toMillis();
    checkSla(p95, overall.errorsCount(), overall.samplesCount(), config)
        .ifPresent(msg -> Assertions.fail(msg));
  }

  /** Devuelve el mensaje de incumplimiento, o vacío si se cumple el SLA. */
  static Optional<String> checkSla(long p95Ms, long errors, long samples, EnvConfig cfg) {
    if (samples == 0) {
      return Optional.of("SLA incumplido (ambiente '" + cfg.env() + "'): no se registró ninguna muestra.");
    }
    double errorPct = errors * 100.0 / samples;
    List<String> problems = new ArrayList<>();
    if (p95Ms > cfg.slaP95Ms()) {
      problems.add("p95 medido " + p95Ms + " ms > umbral " + cfg.slaP95Ms() + " ms (sla.p95.ms)");
    }
    if (errorPct > cfg.slaErrorPct()) {
      problems.add(String.format(Locale.ROOT, "error medido %.2f%% (%d de %d) > umbral %.2f%% (sla.error.pct)",
          errorPct, errors, samples, cfg.slaErrorPct()));
    }
    if (problems.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of("SLA incumplido (ambiente '" + cfg.env() + "'): " + String.join("; ", problems));
  }

  /**
   * Arma el plan: CSV, valores por defecto HTTP y thread group con los pasos. Con reports no nulo agrega los
   * listeners de HTML y JTL. El plan que se exporta a JMX se arma sin reports: esos listeners son una clase propia
   * de la DSL (JMeter solo no la conoce) y apuntan al directorio de esta corrida.
   */
  private DslTestPlan buildPlan(List<ThreadGroupChild> pasos, Reports reports) {
    List<TestPlanChild> children = new ArrayList<>();
    children.add(Feeders.csv(config));
    children.add(httpDefaults()
        .url(config.baseUrl())
        .connectionTimeout(CONNECT_TIMEOUT)
        .responseTimeout(RESPONSE_TIMEOUT));
    children.add(threadGroup()
        .rampToAndHold(
            config.users(),
            Duration.ofSeconds(config.rampSeconds()),
            Duration.ofSeconds(config.holdSeconds()))
        .children(pasos.toArray(new ThreadGroupChild[0])));
    if (reports != null) {
      children.add(reports.htmlReporter());
      children.add(reports.jtlWriter());
    }
    return testPlan(children.toArray(new TestPlanChild[0]));
  }

  /** Solo el valor "true" (sin distinguir mayúsculas) activa la exportación. */
  static boolean jmxRequested(String value) {
    return value != null && value.trim().equalsIgnoreCase("true");
  }

  /** Aviso si -Djmx.export trae un valor que no es true ni false: en ese caso no se exporta. */
  static Optional<String> jmxWarning(String value) {
    if (value == null || value.isBlank() || jmxRequested(value) || value.trim().equalsIgnoreCase("false")) {
      return Optional.empty();
    }
    return Optional.of("-D" + JMX_EXPORT_PROPERTY + "='" + value + "' no se reconoce; usa -D" + JMX_EXPORT_PROPERTY
        + "=true para exportar el plan. No se exporta.");
  }

  /**
   * Guarda el plan como JMX en el directorio de reportes si está activado; si no, no toca el disco.
   * Si el usuario lo pidió y no se puede escribir, falla antes de arrancar la carga.
   */
  static Optional<Path> exportJmx(DslTestPlan plan, Reports reports, boolean enabled) {
    if (!enabled) {
      return Optional.empty();
    }
    try {
      Files.createDirectories(reports.dir());
      plan.saveAsJmx(reports.jmxFile().toString());
    } catch (IOException e) {
      throw new UncheckedIOException("No se pudo exportar el plan a " + reports.jmxFile(), e);
    }
    return Optional.of(reports.jmxFile());
  }

  private List<ThreadGroupChild> withThinkTime(List<ThreadGroupChild> steps) {
    List<ThreadGroupChild> out = new ArrayList<>();
    for (int i = 0; i < steps.size(); i++) {
      out.add(steps.get(i));
      boolean last = i == steps.size() - 1;
      if (!last && config.thinkTimeMs() > 0) {
        out.add(threadPause(Duration.ofMillis(config.thinkTimeMs())));
      }
    }
    return out;
  }

  private static String summarize(TestPlanStats stats) {
    StatsSummary o = stats.overall();
    return String.format(Locale.ROOT,
        "muestras=%d errores=%d p95=%d ms media=%d ms duración=%d s",
        o.samplesCount(), o.errorsCount(), o.sampleTime().perc95().toMillis(),
        o.sampleTime().mean().toMillis(), stats.duration().toSeconds());
  }
}
