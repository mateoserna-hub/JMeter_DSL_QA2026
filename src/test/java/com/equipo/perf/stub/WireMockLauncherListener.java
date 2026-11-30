package com.equipo.perf.stub;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.LauncherSessionListener;

/**
 * Levanta WireMock embebido una vez por ejecución de Maven, con los mismos mappings que usa docker compose
 * (directorio stub/mappings). Solo se compila y se registra con el perfil -Pstub.
 */
public class WireMockLauncherListener implements LauncherSessionListener {

  private WireMockServer server;

  @Override
  public void launcherSessionOpened(LauncherSession session) {
    int port = Integer.getInteger("stub.port", 8089);
    String dir = System.getProperty("stub.dir", "stub");
    try {
      server = new WireMockServer(options().port(port).usingFilesUnderDirectory(dir));
      server.start();
    } catch (RuntimeException e) {
      throw new IllegalStateException("No se pudo iniciar el stub embebido en el puerto " + port
          + ". Si docker compose está arriba, bájalo (docker compose down): se usa una modalidad u otra.", e);
    }
    System.out.println("[stub] WireMock embebido en http://localhost:" + port + " (mappings en " + dir + "/mappings)");
  }

  @Override
  public void launcherSessionClosed(LauncherSession session) {
    if (server != null) {
      server.stop();
      System.out.println("[stub] WireMock embebido detenido");
    }
  }
}
