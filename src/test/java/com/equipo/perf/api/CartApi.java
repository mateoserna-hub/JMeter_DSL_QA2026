package com.equipo.perf.api;

import us.abstracta.jmeter.javadsl.http.DslHttpSampler;

/** Carrito. Requiere haber ejecutado AuthApi.login(). */
public final class CartApi {

  private CartApi() {}

  /** POST /api/cart con el SKU del CSV. Valida 200. */
  public static DslHttpSampler addItem() {
    return ApiSupport.authorized(
            ApiSupport.postJson("AddToCart", "/api/cart", "{\"sku\":\"${SKU}\",\"qty\":1}"))
        .children(ApiSupport.statusIs("200"));
  }
}
