package com.equipo.perf.api;

import static us.abstracta.jmeter.javadsl.JmeterDsl.httpSampler;
import static us.abstracta.jmeter.javadsl.JmeterDsl.responseAssertion;

import us.abstracta.jmeter.javadsl.http.DslHttpSampler;

/** Historial de pedidos. Requiere haber ejecutado AuthApi.login(). */
public final class OrdersApi {

  private OrdersApi() {}

  /** GET /api/orders. Valida 200 y que la respuesta incluya "orders". */
  public static DslHttpSampler list() {
    return ApiSupport.authorized(httpSampler("ListOrders", "/api/orders"))
        .children(ApiSupport.statusIs("200"), responseAssertion().containsSubstrings("\"orders\""));
  }
}
