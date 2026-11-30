package com.equipo.perf.api;

import static us.abstracta.jmeter.javadsl.JmeterDsl.responseAssertion;

import org.apache.http.entity.ContentType;
import us.abstracta.jmeter.javadsl.core.assertions.DslResponseAssertion;
import us.abstracta.jmeter.javadsl.core.assertions.DslResponseAssertion.TargetField;
import us.abstracta.jmeter.javadsl.http.DslHttpSampler;

/** Utilidades compartidas por las clases de api/. No contiene peticiones. */
final class ApiSupport {

  /** Variable JMeter donde AuthApi.login() guarda el token. */
  static final String TOKEN_VAR = "TOKEN";

  private ApiSupport() {}

  static DslHttpSampler authorized(DslHttpSampler sampler) {
    return sampler.header("Authorization", "Bearer ${" + TOKEN_VAR + "}");
  }

  static DslHttpSampler postJson(String label, String path, String body) {
    return new DslHttpSampler(label, path).post(body, ContentType.APPLICATION_JSON);
  }

  static DslResponseAssertion statusIs(String code) {
    return responseAssertion().fieldToTest(TargetField.RESPONSE_CODE).equalsToStrings(code);
  }
}
