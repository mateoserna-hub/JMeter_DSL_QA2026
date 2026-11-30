package com.equipo.perf.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeedersTest {

  @TempDir Path tmp;

  private Path csv(String contenido) throws IOException {
    return Files.writeString(tmp.resolve("datos.csv"), contenido);
  }

  @Test
  void cuentaFilasDeDatosSinElEncabezado() throws IOException {
    assertEquals(3, Feeders.countRows(csv("USER,PASS,SKU\na,b,c\nd,e,f\ng,h,i\n")));
  }

  @Test
  void ignoraLineasEnBlancoYElSaltoFinal() throws IOException {
    assertEquals(2, Feeders.countRows(csv("USER,PASS,SKU\n\na,b,c\n\nd,e,f\n\n\n")));
  }

  @Test
  void archivoSoloConEncabezadoTieneCeroFilas() throws IOException {
    assertEquals(0, Feeders.countRows(csv("USER,PASS,SKU\n")));
    assertEquals(0, Feeders.countRows(csv("")));
  }

  @Test
  void advierteCuandoLosHilosSuperanLasFilasIndicandoAmbosValores() throws IOException {
    Path f = csv("USER,PASS,SKU\na,b,c\nd,e,f\ng,h,i\n");
    String msg = Feeders.rowWarning(5, f).orElseThrow();
    assertTrue(msg.contains("hilos=5"), msg);
    assertTrue(msg.contains("filas=3"), msg);
    assertTrue(msg.contains("datos.csv"), msg);
  }

  @Test
  void advierteConUnSoloHiloDeMasQueFilas() throws IOException {
    assertTrue(Feeders.rowWarning(4, csv("USER,PASS,SKU\na,b,c\nd,e,f\ng,h,i\n")).isPresent());
  }

  @Test
  void noAdvierteCuandoLosHilosIgualanLasFilas() throws IOException {
    assertEquals(Optional.empty(), Feeders.rowWarning(3, csv("USER,PASS,SKU\na,b,c\nd,e,f\ng,h,i\n")));
  }

  @Test
  void noAdvierteCuandoHayMasFilasQueHilos() throws IOException {
    assertEquals(Optional.empty(), Feeders.rowWarning(2, csv("USER,PASS,SKU\na,b,c\nd,e,f\ng,h,i\n")));
  }

  @Test
  void noFallaSiElArchivoNoSePuedeLeer() {
    assertEquals(Optional.empty(), Feeders.rowWarning(10, tmp.resolve("no-existe.csv")));
  }
}
