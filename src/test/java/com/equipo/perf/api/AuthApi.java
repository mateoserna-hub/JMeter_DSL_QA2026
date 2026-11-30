package com.equipo.perf.api;

import static us.abstracta.jmeter.javadsl.JmeterDsl.jsonExtractor;
import static us.abstracta.jmeter.javadsl.JmeterDsl.responseAssertion;

import us.abstracta.jmeter.javadsl.core.postprocessors.DslJsonExtractor.JsonQueryLanguage;
import us.abstracta.jmeter.javadsl.http.DslHttpSampler;

/** Autenticación. Las columnas USER y PASS vienen del CSV de datos. */
public final class AuthApi {

  private AuthApi() {}

  /**
   * POST /api/login. Valida 200 y que haya token; lo guarda en la variable TOKEN.
   * El DSL 2.3 usa JMESPath por defecto; se fuerza JSONPath para que "$.token" sea válido.
   */
  public static DslHttpSampler login() {
    return ApiSupport.postJson("Login", "/api/login", "{\"user\":\"${USER}\",\"pass\":\"${PASS}\"}")
        .children(
            jsonExtractor(ApiSupport.TOKEN_VAR, "$.token").queryLanguage(JsonQueryLanguage.JSON_PATH),
            ApiSupport.statusIs("200"),
            responseAssertion().containsSubstrings("\"token\""));
  }
}
