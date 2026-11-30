package com.equipo.perf.flows.support;

import com.equipo.perf.api.AuthApi;
import com.equipo.perf.core.BaseFlowTest;
import java.util.List;
import us.abstracta.jmeter.javadsl.core.threadgroups.BaseThreadGroup.ThreadGroupChild;

/**
 * Base para flujos que necesitan sesión: ejecuta AuthApi.login() antes de los pasos del flujo.
 * Vive en flows/support porque core no puede conocer AuthApi (ver docs/decisions/001).
 */
public abstract class AuthenticatedFlowTest extends BaseFlowTest {

  @Override
  protected List<ThreadGroupChild> prelude() {
    return List.of(AuthApi.login());
  }
}
