package com.equipo.perf.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.equipo.perf.core.config.EnvConfig;
import com.equipo.perf.core.config.LoadProfile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Guarda la coherencia del data/users.csv del proyecto con los ambientes y el perfil stress. */
class UsersCsvTest {

  private static final Path CSV = Path.of("data", "users.csv");

  @Test
  void tieneEncabezadoYFilasCompletasSinRepetidos() throws IOException {
    List<String> lineas = Files.readAllLines(CSV).stream().filter(l -> !l.isBlank()).toList();
    assertEquals("USER,PASS,SKU", lineas.get(0));
    Set<String> usuarios = new HashSet<>();
    for (String fila : lineas.subList(1, lineas.size())) {
      String[] c = fila.split(",", -1);
      assertEquals(3, c.length, "Fila con columnas distintas de 3: " + fila);
      for (String v : c) {
        assertTrue(!v.isBlank(), "Valor vacío en la fila: " + fila);
      }
      assertTrue(usuarios.add(c[0]), "Usuario repetido: " + c[0]);
    }
  }

  @Test
  void alcanzanLasFilasParaStressEnCadaAmbiente() throws IOException {
    long filas = Feeders.countRows(CSV);
    for (String env : new String[] {"local", "qa", "stg"}) {
      Map<String, String> sys = new HashMap<>();
      sys.put("env", env);
      sys.put("profile", LoadProfile.STRESS.id());
      EnvConfig c = EnvConfig.resolve(sys, EnvConfig.class.getClassLoader()::getResourceAsStream,
          Path.of("").toAbsolutePath());
      assertTrue(c.users() <= filas,
          "Con stress, '" + env + "' lanza " + c.users() + " hilos pero data/users.csv tiene " + filas + " filas");
    }
  }
}
