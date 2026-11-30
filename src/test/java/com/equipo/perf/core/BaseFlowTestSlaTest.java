package com.equipo.perf.core;

import static org.junit.jupiter.api.Assertions.*;

import com.equipo.perf.core.config.EnvConfig;
import com.equipo.perf.core.config.LoadProfile;
import org.junit.jupiter.api.Test;

class BaseFlowTestSlaTest {

  private static final EnvConfig CFG =
      new EnvConfig("qa", "http://x", 1, 1, 1, 0, 1000, 1.0, "data/users.csv", LoadProfile.LOAD);

  @Test
  void cumpleCuandoEstaBajoLosUmbrales() {
    assertTrue(BaseFlowTest.checkSla(900, 0, 100, CFG).isEmpty());
  }

  @Test
  void valoresIgualesAlUmbralCumplen() {
    assertTrue(BaseFlowTest.checkSla(1000, 1, 100, CFG).isEmpty());
  }

  @Test
  void fallaPorP95MostrandoMedidoYUmbral() {
    String msg = BaseFlowTest.checkSla(1500, 0, 100, CFG).orElseThrow();
    assertTrue(msg.contains("1500 ms"), msg);
    assertTrue(msg.contains("1000 ms"), msg);
    assertTrue(msg.contains("'qa'"), msg);
    assertFalse(msg.contains("error medido"), msg);
  }

  @Test
  void fallaPorPorcentajeDeError() {
    String msg = BaseFlowTest.checkSla(100, 5, 100, CFG).orElseThrow();
    assertTrue(msg.contains("5.00%"), msg);
    assertTrue(msg.contains("1.00%"), msg);
    assertFalse(msg.contains("p95"), msg);
  }

  @Test
  void reportaAmbosIncumplimientos() {
    String msg = BaseFlowTest.checkSla(2000, 50, 100, CFG).orElseThrow();
    assertTrue(msg.contains("p95") && msg.contains("error medido"), msg);
  }

  @Test
  void sinMuestrasFalla() {
    assertTrue(BaseFlowTest.checkSla(0, 0, 0, CFG).orElseThrow().contains("ninguna muestra"));
  }
}
