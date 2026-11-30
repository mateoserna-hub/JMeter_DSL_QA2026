package com.equipo.perf.flows;

import com.equipo.perf.api.OrdersApi;
import com.equipo.perf.flows.support.AuthenticatedFlowTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Historial de pedidos. Reutiliza AuthApi.login() heredado de AuthenticatedFlowTest, sin duplicarlo. */
@Tag("perf")
class OrderHistoryFlowTest extends AuthenticatedFlowTest {

  @Test
  void orderHistory() {
    run(OrdersApi.list());
  }
}
