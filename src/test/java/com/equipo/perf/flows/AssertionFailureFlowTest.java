package com.equipo.perf.flows;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static us.abstracta.jmeter.javadsl.JmeterDsl.responseAssertion;

import com.equipo.perf.api.OrdersApi;
import com.equipo.perf.flows.support.AuthenticatedFlowTest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.opentest4j.AssertionFailedError;

/**
 * Prueba negativa: una aserción que no se cumple debe contar como error y hacer fallar el SLA.
 * No es un flujo de negocio: usa carga mínima y se puede excluir con -DexcludedGroups=negativo.
 */
@Tag("perf")
@Tag("negativo")
class AssertionFailureFlowTest extends AuthenticatedFlowTest {

  private static final Map<String, String> PREVIOS = new HashMap<>();
  private static final String[] CLAVES = {"users", "ramp.seconds", "hold.seconds", "profile"};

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

  @Test
  void asercionFallidaCuentaComoErrorYFallaElSla() throws IOException {
    AssertionFailedError e = assertThrows(AssertionFailedError.class,
        () -> run(OrdersApi.list().children(responseAssertion().containsSubstrings("VALOR_QUE_NO_EXISTE"))));
    assertTrue(e.getMessage().contains("error medido"), e.getMessage());
    assertTrue(e.getMessage().contains("sla.error.pct"), e.getMessage());

    List<String> filas = filasDelUltimoJtl();
    long fallidas = filas.stream().filter(l -> l.split(",", -1)[2].equals("ListOrders") && l.split(",", -1)[7].equals("false")).count();
    long loginOk = filas.stream().filter(l -> l.split(",", -1)[2].equals("Login") && l.split(",", -1)[7].equals("true")).count();
    assertTrue(fallidas > 0, "El JTL debe tener ListOrders con success=false");
    assertTrue(loginOk > 0, "El login no debe verse afectado");
    assertEquals(0, filas.stream().filter(l -> l.split(",", -1)[2].equals("Login") && l.split(",", -1)[7].equals("false")).count());
  }

  private static List<String> filasDelUltimoJtl() throws IOException {
    Path flujo = Path.of("target", "reports", AssertionFailureFlowTest.class.getSimpleName());
    try (Stream<Path> dirs = Files.list(flujo)) {
      Path ultimo = dirs.max(Path::compareTo).orElseThrow();
      return Files.readAllLines(ultimo.resolve("resultados.jtl")).stream().skip(1).toList();
    }
  }
}
