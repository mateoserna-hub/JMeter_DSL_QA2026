package com.equipo.perf.core.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnvConfigTest {

  private static final String DEFAULT = String.join("\n",
      "users=1", "ramp.seconds=5", "hold.seconds=30", "think.time.ms=500",
      "sla.p95.ms=1000", "sla.error.pct=1.0", "data.file=data/users.csv", "profile=load");

  @TempDir Path dir;
  private final Map<String, String> files = new HashMap<>();
  private final Map<String, String> sys = new HashMap<>();

  @BeforeEach
  void preparar() throws IOException {
    Files.createDirectories(dir.resolve("data"));
    Files.writeString(dir.resolve("data/users.csv"), "USER,PASS,SKU\nu,p,s\n");
    files.put("env/default.properties", DEFAULT);
    files.put("env/stg.properties", "base.url=https://stg.example.com\nusers=5\nhold.seconds=45");
    files.put("env/local.properties", "base.url=http://localhost:8089\nusers=2");
  }

  private EnvConfig resolve() {
    Function<String, InputStream> opener = name -> files.containsKey(name)
        ? new ByteArrayInputStream(files.get(name).getBytes(StandardCharsets.UTF_8))
        : null;
    return EnvConfig.resolve(sys, opener, dir);
  }

  @Test
  void ambientePorDefectoEsLocal() {
    EnvConfig c = resolve();
    assertEquals("local", c.env());
    assertEquals("http://localhost:8089", c.baseUrl());
    assertEquals(2, c.users());
  }

  @Test
  void archivoDeAmbienteSobrescribeDefault() {
    sys.put("env", "stg");
    EnvConfig c = resolve();
    assertEquals(5, c.users());
    assertEquals(45, c.holdSeconds());
    assertEquals(5, c.rampSeconds());
    assertEquals(1000, c.slaP95Ms());
  }

  @Test
  void propiedadDeSistemaGanaSobreArchivos() {
    sys.put("env", "stg");
    sys.put("base.url", "http://otro:1");
    sys.put("sla.p95.ms", "250");
    EnvConfig c = resolve();
    assertEquals("http://otro:1", c.baseUrl());
    assertEquals(250, c.slaP95Ms());
  }

  @Test
  void stressMultiplicaValoresDelArchivo() {
    sys.put("env", "stg");
    sys.put("profile", "stress");
    assertEquals(15, resolve().users());
  }

  @Test
  void stressNoMultiplicaUsersPorD() {
    sys.put("env", "stg");
    sys.put("profile", "stress");
    sys.put("users", "5");
    assertEquals(5, resolve().users());
  }

  @Test
  void stressNoTocaRampNiHold() {
    sys.put("env", "stg");
    sys.put("profile", "stress");
    sys.put("hold.seconds", "60");
    EnvConfig c = resolve();
    assertEquals(60, c.holdSeconds());
    assertEquals(15, c.users());
  }

  @Test
  void smokeAplicaValoresFijosSobreLosDelArchivo() {
    sys.put("env", "stg");
    sys.put("profile", "smoke");
    EnvConfig c = resolve();
    assertEquals(1, c.users());
    assertEquals(1, c.rampSeconds());
    assertEquals(30, c.holdSeconds());
  }

  @Test
  void smokeRespetaHoldExplicito() {
    sys.put("profile", "smoke");
    sys.put("hold.seconds", "60");
    EnvConfig c = resolve();
    assertEquals(60, c.holdSeconds());
    assertEquals(1, c.users());
  }

  @Test
  void perfilPorDefectoViveEnDefaultProperties() {
    assertEquals(LoadProfile.LOAD, resolve().profile());
  }

  @Test
  void faltaClaveNombraLaClaveYElAmbiente() {
    files.put("env/local.properties", "users=2");
    IllegalStateException e = assertThrows(IllegalStateException.class, this::resolve);
    assertTrue(e.getMessage().contains("base.url"), e.getMessage());
    assertTrue(e.getMessage().contains("local"), e.getMessage());
  }

  @Test
  void faltaArchivoDeAmbienteNombraRutaYAmbiente() {
    sys.put("env", "qa");
    IllegalStateException e = assertThrows(IllegalStateException.class, this::resolve);
    assertTrue(e.getMessage().contains("env/qa.properties"), e.getMessage());
    assertTrue(e.getMessage().contains("'qa'"), e.getMessage());
  }

  @Test
  void faltaArchivoDeDatosNombraRutaYAmbiente() {
    sys.put("data.file", "data/no-existe.csv");
    IllegalStateException e = assertThrows(IllegalStateException.class, this::resolve);
    assertTrue(e.getMessage().contains("data/no-existe.csv"), e.getMessage());
    assertTrue(e.getMessage().contains("'local'"), e.getMessage());
  }

  @Test
  void perfilDesconocidoListaLosValidos() {
    sys.put("profile", "soak");
    IllegalStateException e = assertThrows(IllegalStateException.class, this::resolve);
    assertTrue(e.getMessage().contains("smoke, load, stress"), e.getMessage());
  }

  @Test
  void valorNumericoInvalidoNombraLaClave() {
    sys.put("users", "abc");
    IllegalStateException e = assertThrows(IllegalStateException.class, this::resolve);
    assertTrue(e.getMessage().contains("users"), e.getMessage());
    assertTrue(e.getMessage().contains("'local'"), e.getMessage());
  }

  @Test
  void ambienteConCaracteresInvalidosSeRechaza() {
    sys.put("env", "../x");
    assertThrows(IllegalStateException.class, this::resolve);
  }

  @Test
  void archivosRealesDelProyectoSonValidos() {
    for (String env : new String[] {"local", "qa", "stg"}) {
      Map<String, String> s = new HashMap<>();
      s.put("env", env);
      ClassLoader cl = EnvConfig.class.getClassLoader();
      EnvConfig c = EnvConfig.resolve(s, cl::getResourceAsStream, Path.of("").toAbsolutePath());
      assertEquals(env, c.env());
      assertEquals(LoadProfile.LOAD, c.profile());
    }
  }
}
