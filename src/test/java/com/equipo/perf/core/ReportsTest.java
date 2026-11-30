package com.equipo.perf.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ReportsTest {

  @Test
  void rutaSigueElFormatoFlujoYMarcaDeTiempo() {
    Reports r = Reports.forFlow(Path.of("target", "reports"), "CheckoutFlowTest",
        LocalDateTime.of(2026, 3, 9, 14, 5, 7));
    assertEquals(Path.of("target", "reports", "CheckoutFlowTest", "20260309-140507"), r.dir());
    assertEquals(r.dir().resolve("html"), r.htmlDir());
    assertEquals(r.dir().resolve("resultados.jtl"), r.jtlFile());
  }
}
