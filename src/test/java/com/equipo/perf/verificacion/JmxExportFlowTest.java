package com.equipo.perf.verificacion;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.equipo.perf.api.OrdersApi;
import com.equipo.perf.flows.support.AuthenticatedFlowTest;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Verifica la exportación opcional del plan a JMX (-Djmx.export=true) con una corrida real mínima contra el stub:
 * sin la bandera no aparece plan.jmx; con la bandera aparece junto al reporte, sin clases propias de la DSL
 * (para que JMeter lo abra) y sin quitar el reporte HTML. Se puede excluir con -DexcludedGroups=verificacion.
 */
@Tag("perf")
@Tag("verificacion")
class JmxExportFlowTest extends AuthenticatedFlowTest {

  private static final String STUB = "http://localhost:" + Integer.getInteger("stub.port", 8089);
  private static final String[] CLAVES = {"users", "ramp.seconds", "hold.seconds", "profile", "jmx.export"};
  private static final Map<String, String> PREVIOS = new HashMap<>();

  @BeforeAll
  static void cargaMinima() {
    for (String k : CLAVES) {
      PREVIOS.put(k, System.getProperty(k));
    }
    System.setProperty("profile", "load");
    System.setProperty("users", "1");
    System.setProperty("ramp.seconds", "1");
    System.setProperty("hold.seconds", "3");
  }

  @AfterAll
  static void restaurar() {
    PREVIOS.forEach((k, v) -> {
      if (v == null) {
        System.clearProperty(k);
      } else {
        System.setProperty(k, v);
      }
    });
  }

  @BeforeEach
  void stubDisponible() {
    boolean responde;
    try {
      responde = HttpClient.newHttpClient().send(
          HttpRequest.newBuilder(URI.create(STUB + "/__admin/mappings")).GET().build(),
          HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
    } catch (IOException e) {
      responde = false;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      responde = false;
    }
    assumeTrue(responde, "El stub no responde en " + STUB + ": se omite la verificación.");
  }

  @Test
  void sin_la_bandera_no_se_exporta_nada_y_el_reporte_sigue_igual() throws IOException {
    System.clearProperty("jmx.export");

    run(OrdersApi.list());

    Path dir = ultimoDirectorio();
    assertFalse(Files.exists(dir.resolve("plan.jmx")), "Por defecto no debe existir plan.jmx");
    assertTrue(Files.isRegularFile(dir.resolve("html").resolve("index.html")));
    assertTrue(Files.isRegularFile(dir.resolve("resultados.jtl")));
  }

  @Test
  void con_la_bandera_se_exporta_un_plan_portable_junto_al_reporte() throws IOException {
    System.setProperty("jmx.export", "true");

    run(OrdersApi.list());

    Path dir = ultimoDirectorio();
    Path jmx = dir.resolve("plan.jmx");
    assertTrue(Files.isRegularFile(jmx), "Debe existir " + jmx);
    String xml = Files.readString(jmx);
    assertTrue(xml.contains("<jmeterTestPlan"), "No parece un JMX");
    assertTrue(xml.contains("/api/login") && xml.contains("/api/orders"), "Faltan las peticiones del flujo");
    assertFalse(xml.contains("us.abstracta"), "El JMX no debe depender de clases de la DSL");
    assertFalse(xml.contains("ResultCollector"), "El JMX exportado no lleva listeners de reporte");
    assertTrue(Files.isRegularFile(dir.resolve("html").resolve("index.html")), "El reporte HTML debe seguir generándose");
    assertTrue(Files.isRegularFile(dir.resolve("resultados.jtl")));
  }

  private static Path ultimoDirectorio() throws IOException {
    Path flujo = Path.of("target", "reports", JmxExportFlowTest.class.getSimpleName());
    try (Stream<Path> dirs = Files.list(flujo)) {
      return dirs.max(Path::compareTo).orElseThrow();
    }
  }
}
