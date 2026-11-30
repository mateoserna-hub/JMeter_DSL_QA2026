package com.equipo.perf.api;

import us.abstracta.jmeter.javadsl.http.DslHttpSampler;

/** Cierre de compra. Requiere haber ejecutado AuthApi.login(). */
public final class CheckoutApi {

  private CheckoutApi() {}

  /** POST /api/checkout. Valida 201. */
  public static DslHttpSampler checkout() {
    return ApiSupport.authorized(ApiSupport.postJson("Checkout", "/api/checkout", "{\"payment\":\"CARD\"}"))
        .children(ApiSupport.statusIs("201"));
  }
}
