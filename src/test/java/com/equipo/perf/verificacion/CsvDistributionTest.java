package com.equipo.perf.verificacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static us.abstracta.jmeter.javadsl.JmeterDsl.csvDataSet;
import static us.abstracta.jmeter.javadsl.JmeterDsl.httpDefaults;
import static us.abstracta.jmeter.javadsl.JmeterDsl.testPlan;
import static us.abstracta.jmeter.javadsl.JmeterDsl.threadGroup;

import com.equipo.perf.api.AuthApi;
import com.equipo.perf.api.CartApi;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import us.abstracta.jmeter.javadsl.core.TestPlanStats;
import us.abstracta.jmeter.javadsl.core.configs.DslCsvDataSet;
import us.abstracta.jmeter.javadsl.core.configs.DslCsvDataSet.Sharing;

/**
 * Verifica cómo el DSL 2.3 reparte las filas del CSV: reciclado, fin de datos y compartición entre hilos.
 * Los casos de reciclado y compartición usan las primeras 5 filas de data/users.csv (fixture temporal), por lo que
 * no dependen del tamaño del archivo; el último caso usa el archivo completo.
 * Lee lo que realmente llegó al stub desde el journal de peticiones de WireMock (/__admin/requests), por lo que
 * funciona con el stub embebido y con el de Docker. Siempre apunta a localhost (nunca a un ambiente real) y se
 * omite si el stub no responde. Se puede excluir con -DexcludedGroups=verificacion.
 */
@Tag("perf")
@Tag("verificacion")
class CsvDistributionTest {

  private static final String STUB = "http://localhost:" + Integer.getInteger("stub.port", 8089);
  private static final String CSV = "data/users.csv";
  private static final Pattern PETICION = Pattern.compile(
      "\"url\"\\s*:\\s*\"([^\"]+)\".*?\"body\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"", Pattern.DOTALL);

  private final HttpClient http = HttpClient.newHttpClient();

  /** Una petición recibida por el stub, en orden de llegada. */
  private record Recibida(String url, String cuerpo) {
    String campo(String nombre) {
      Matcher m = Pattern.compile("\"" + nombre + "\":\"([^\"]+)\"").matcher(cuerpo);
      return m.find() ? m.group(1) : null;
    }
  }

  @BeforeEach
  void stubDisponible() {
    assumeTrue(adminResponde(), "El stub no responde en " + STUB + ": se omite la verificación.");
  }

  @Test
  void recicla_las_filas_y_mantiene_la_misma_fila_dentro_de_una_iteracion(@TempDir Path tmp) throws Exception {
    // 1 hilo, 12 iteraciones, 5 filas: 01..05, 01..05, 01, 02.
    List<String[]> filas = primerasFilas(5);
    Resultado r = ejecutar(1, 12, UnaryOperator.identity(), fixture(tmp, 5));

    assertEquals(0, r.stats().overall().errorsCount(), "El stub solo acepta valores reales del CSV");
    List<String> esperadoUsers = new ArrayList<>();
    List<String> esperadoSkus = new ArrayList<>();
    for (int i = 0; i < 12; i++) {
      esperadoUsers.add(filas.get(i % 5)[0]);
      esperadoSkus.add(filas.get(i % 5)[2]);
    }
    assertEquals(esperadoUsers, r.campos("/api/login", "user"));
    assertEquals(esperadoSkus, r.campos("/api/cart", "sku"));
  }

  @Test
  void por_defecto_las_filas_se_comparten_entre_todos_los_hilos(@TempDir Path tmp) throws Exception {
    // 3 hilos x 2 iteraciones = 6 lecturas sobre 5 filas: cada fila una vez y la primera se repite.
    List<String[]> filas = primerasFilas(5);
    Resultado r = ejecutar(3, 2, UnaryOperator.identity(), fixture(tmp, 5));

    assertEquals(0, r.stats().overall().errorsCount());
    Map<String, Long> esperado = new TreeMap<>();
    filas.forEach(f -> esperado.put(f[0], 1L));
    esperado.put(filas.get(0)[0], 2L);
    assertEquals(esperado, r.conteo("/api/login", "user"));
  }

  @Test
  void con_sharing_THREAD_cada_hilo_recorre_el_archivo_completo(@TempDir Path tmp) throws Exception {
    // 3 hilos x 2 iteraciones, cada hilo con su propio cursor: todos leen la fila 1 y la fila 2.
    List<String[]> filas = primerasFilas(5);
    Resultado r = ejecutar(3, 2, csv -> csv.sharedIn(Sharing.THREAD), fixture(tmp, 5));

    assertEquals(0, r.stats().overall().errorsCount());
    assertEquals(Map.of(filas.get(0)[0], 3L, filas.get(1)[0], 3L), r.conteo("/api/login", "user"));
  }

  @Test
  void con_stopThreadOnEOF_el_hilo_se_detiene_al_terminar_el_archivo(@TempDir Path tmp) throws Exception {
    List<String[]> filas = primerasFilas(3);
    Resultado r = ejecutar(1, 10, DslCsvDataSet::stopThreadOnEOF, fixture(tmp, 3));

    assertEquals(filas.stream().map(f -> f[0]).toList(), r.campos("/api/login", "user"));
    assertEquals(filas.stream().map(f -> f[2]).toList(), r.campos("/api/cart", "sku"));
    assertEquals(0, r.stats().overall().errorsCount());
  }

  @Test
  void con_15_hilos_y_el_csv_completo_ninguna_fila_se_repite() throws Exception {
    // Caso stress de stg (5 usuarios x 3): el CSV del proyecto debe tener al menos 15 filas.
    long filas = Files.readAllLines(Path.of(CSV)).stream().filter(l -> !l.isBlank()).count() - 1;
    assertTrue(filas >= 15, "data/users.csv tiene " + filas + " filas; se necesitan al menos 15");

    Resultado r = ejecutar(15, 1, UnaryOperator.identity(), CSV);

    assertEquals(0, r.stats().overall().errorsCount());
    assertEquals(15, r.campos("/api/login", "user").size());
    assertEquals(15, r.conteo("/api/login", "user").size(), "Cada hilo debe haber usado un usuario distinto");
  }

  // ---- utilidades ----

  /** Primeras n filas de datos de data/users.csv como {USER, PASS, SKU}. */
  private static List<String[]> primerasFilas(int n) throws IOException {
    return Files.readAllLines(Path.of(CSV)).stream().filter(l -> !l.isBlank()).skip(1).limit(n)
        .map(l -> l.split(",", -1)).toList();
  }

  /** CSV temporal con el encabezado y las primeras n filas de data/users.csv. */
  private static String fixture(Path tmp, int n) throws IOException {
    List<String> lineas = Files.readAllLines(Path.of(CSV)).stream().filter(l -> !l.isBlank()).toList();
    Path f = tmp.resolve("primeras-" + n + ".csv");
    Files.write(f, lineas.subList(0, n + 1));
    return f.toString();
  }

  private record Resultado(TestPlanStats stats, List<Recibida> recibidas) {
    List<String> campos(String url, String campo) {
      return recibidas.stream().filter(p -> p.url().equals(url)).map(p -> p.campo(campo)).toList();
    }

    Map<String, Long> conteo(String url, String campo) {
      Map<String, Long> out = new TreeMap<>();
      campos(url, campo).forEach(v -> out.merge(v, 1L, Long::sum));
      return out;
    }
  }

  private Resultado ejecutar(int hilos, int iteraciones, UnaryOperator<DslCsvDataSet> csvConfig, String archivo)
      throws IOException, InterruptedException {
    http.send(HttpRequest.newBuilder(URI.create(STUB + "/__admin/requests")).DELETE().build(),
        HttpResponse.BodyHandlers.discarding());
    TestPlanStats stats = testPlan(
        csvConfig.apply(csvDataSet(archivo)),
        httpDefaults().url(STUB),
        threadGroup(hilos, iteraciones, AuthApi.login(), CartApi.addItem())).run();
    return new Resultado(stats, leerJournal());
  }

  /** Peticiones en orden de llegada (WireMock las devuelve de la más reciente a la más antigua). */
  private List<Recibida> leerJournal() throws IOException, InterruptedException {
    String json = http.send(HttpRequest.newBuilder(URI.create(STUB + "/__admin/requests")).GET().build(),
        HttpResponse.BodyHandlers.ofString()).body();
    List<Recibida> out = new ArrayList<>();
    Matcher m = PETICION.matcher(json);
    while (m.find()) {
      out.add(new Recibida(m.group(1), m.group(2).replace("\\\"", "\"").replace("\\\\", "\\")));
    }
    Collections.reverse(out);
    return out;
  }

  private boolean adminResponde() {
    try {
      return http.send(HttpRequest.newBuilder(URI.create(STUB + "/__admin/mappings")).GET().build(),
          HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
    } catch (IOException e) {
      return false;
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      return false;
    }
  }
}
