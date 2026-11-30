package com.equipo.perf.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static us.abstracta.jmeter.javadsl.JmeterDsl.httpSampler;
import static us.abstracta.jmeter.javadsl.JmeterDsl.testPlan;
import static us.abstracta.jmeter.javadsl.JmeterDsl.threadGroup;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import us.abstracta.jmeter.javadsl.core.DslTestPlan;

class JmxExportTest {

  @TempDir Path tmp;

  private static DslTestPlan planMinimo() {
    return testPlan(threadGroup(1, 1, httpSampler("Prueba", "http://localhost:1/x")));
  }

  private Reports reports() {
    return Reports.forFlow(tmp.resolve("reports"), "MiFlowTest", LocalDateTime.of(2026, 3, 9, 14, 5, 7));
  }

  @Test
  void soloElValorTrueActivaLaExportacion() {
    assertTrue(BaseFlowTest.jmxRequested("true"));
    assertTrue(BaseFlowTest.jmxRequested("TRUE"));
    assertTrue(BaseFlowTest.jmxRequested(" True "));
    assertFalse(BaseFlowTest.jmxRequested(null));
    assertFalse(BaseFlowTest.jmxRequested(""));
    assertFalse(BaseFlowTest.jmxRequested("false"));
    assertFalse(BaseFlowTest.jmxRequested("yes"));
    assertFalse(BaseFlowTest.jmxRequested("1"));
  }

  @Test
  void valoresNoReconocidosAvisanYNoExportan() {
    String msg = BaseFlowTest.jmxWarning("yes").orElseThrow();
    assertTrue(msg.contains("'yes'"), msg);
    assertTrue(msg.contains("-Djmx.export=true"), msg);
    assertEquals(Optional.empty(), BaseFlowTest.jmxWarning(null));
    assertEquals(Optional.empty(), BaseFlowTest.jmxWarning(""));
    assertEquals(Optional.empty(), BaseFlowTest.jmxWarning("true"));
    assertEquals(Optional.empty(), BaseFlowTest.jmxWarning("false"));
  }

  @Test
  void rutaDelPlanEstaJuntoAlReporte() {
    Reports r = reports();
    assertEquals(r.dir().resolve("plan.jmx"), r.jmxFile());
    assertEquals(tmp.resolve("reports").resolve("MiFlowTest").resolve("20260309-140507").resolve("plan.jmx"),
        r.jmxFile());
  }

  @Test
  void desactivadoNoCreaArchivosNiDirectorios() {
    Reports r = reports();
    assertEquals(Optional.empty(), BaseFlowTest.exportJmx(planMinimo(), r, false));
    assertFalse(Files.exists(r.jmxFile()));
    assertFalse(Files.exists(r.dir()), "El comportamiento por defecto no debe tocar el disco");
  }

  @Test
  void siNoSePuedeEscribirFallaConUnMensajeQueNombraLaRuta() throws IOException {
    // "reports" es un archivo, no un directorio: no se puede crear el destino del reporte.
    Files.writeString(tmp.resolve("reports"), "bloqueo");
    Reports r = reports();

    UncheckedIOException e = assertThrows(UncheckedIOException.class, () -> BaseFlowTest.exportJmx(planMinimo(), r, true));

    assertTrue(e.getMessage().contains("plan.jmx"), e.getMessage());
  }

  @Test
  void activadoGeneraElJmxJuntoAlReporteYLaDslPuedeLeerloDeVuelta() throws IOException {
    Reports r = reports();

    Optional<Path> generado = BaseFlowTest.exportJmx(planMinimo(), r, true);

    assertEquals(Optional.of(r.jmxFile()), generado);
    assertTrue(Files.isRegularFile(r.jmxFile()));
    String xml = Files.readString(r.jmxFile());
    assertTrue(xml.contains("<jmeterTestPlan"), "No parece un JMX");
    assertTrue(xml.contains("localhost"), "Falta la petición del plan");
    assertNotNull(DslTestPlan.fromJmx(r.jmxFile().toString()));
  }
}
