package com.equipo.perf.core.config;

import static org.junit.jupiter.api.Assertions.*;

import com.equipo.perf.core.config.LoadProfile.Explicit;
import com.equipo.perf.core.config.LoadProfile.Load;
import org.junit.jupiter.api.Test;

class LoadProfileTest {

  private static final Load FILE = new Load(5, 10, 60);

  @Test
  void smokeFijaUnUsuarioRampaUnoYHold30() {
    assertEquals(new Load(1, 1, 30), LoadProfile.SMOKE.apply(FILE, Explicit.NONE));
  }

  @Test
  void loadDejaLosValoresResueltos() {
    assertEquals(FILE, LoadProfile.LOAD.apply(FILE, Explicit.NONE));
  }

  @Test
  void stressMultiplicaSoloUsuariosDelArchivo() {
    assertEquals(new Load(15, 10, 60), LoadProfile.STRESS.apply(FILE, Explicit.NONE));
  }

  @Test
  void stressNoMultiplicaUsuariosExplicitos() {
    assertEquals(new Load(5, 10, 60), LoadProfile.STRESS.apply(FILE, new Explicit(true, false, false)));
  }

  @Test
  void smokeRespetaValoresExplicitos() {
    assertEquals(new Load(5, 10, 60), LoadProfile.SMOKE.apply(FILE, new Explicit(true, true, true)));
    assertEquals(new Load(1, 10, 30), LoadProfile.SMOKE.apply(FILE, new Explicit(false, true, false)));
  }

  @Test
  void parseAceptaMayusculasYEspacios() {
    assertEquals(LoadProfile.STRESS, LoadProfile.parse(" Stress "));
  }

  @Test
  void perfilDesconocidoListaLosValidos() {
    IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> LoadProfile.parse("soak"));
    assertTrue(e.getMessage().contains("soak"));
    assertTrue(e.getMessage().contains("smoke, load, stress"), e.getMessage());
  }
}
