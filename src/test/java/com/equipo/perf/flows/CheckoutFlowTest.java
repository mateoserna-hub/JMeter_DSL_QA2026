package com.equipo.perf.flows;

import com.equipo.perf.api.*;
import com.equipo.perf.flows.support.AuthenticatedFlowTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("perf")
class CheckoutFlowTest extends AuthenticatedFlowTest {
  @Test
  void checkout() {
    run(CartApi.addItem(), CheckoutApi.checkout());
  }
}
