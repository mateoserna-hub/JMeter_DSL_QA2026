# Evidencia 09: el login se ejecuta en cada iteración

> **Aclaración:** corrida contra el stub WireMock (no contra un sistema real). Las cifras **no son línea base de ningún sistema real**; con un stub de ~1 ms el tiempo de iteración lo marca la pausa de 500 ms.

Experimento descartable (no forma parte del proyecto): tres planes DSL con 3 hilos, rampa de 1 s y hold de 15 s, mismos datos (`data/users.csv`) y pausa de 500 ms entre pasos.

| Plan | Estructura de hijos |
|---|---|
| A. Login por iteración (hoy) | `login, pausa, cart, pausa, checkout` |
| B1. Una vez por hilo, pausa dentro | `onceOnlyController(login, pausa), cart, pausa, checkout` |
| B2. Una vez por hilo, pausa fuera | `onceOnlyController(login), pausa, cart, pausa, checkout` |

## Resultado

| Plan | Login | AddToCart | Checkout | Total | Errores | Duración | req/s | iteraciones/s |
|---|---|---|---|---|---|---|---|---|
| A | 48 | 46 | 45 | 139 | 0 | 16,1 s | 8,65 | 2,80 |
| B1 | **3** | 90 | 87 | 180 | 0 | 16,0 s | 11,24 | 5,43 |
| B2 | **3** | 46 | 45 | 94 | 0 | 16,0 s | 5,87 | 2,81 |

- **Plan A confirma que el login corre en cada iteración:** hay un login por cada checkout (la diferencia de 3 son iteraciones en curso al terminar el hold).
- **`onceOnlyController` hace un login por hilo:** 3 logins con 3 hilos.
- **B1 frente a A:** +30 % de peticiones totales y +94 % de iteraciones de negocio por segundo.
- **B2 frente a A:** −32 % de peticiones totales y las mismas iteraciones por segundo. Si la pausa queda fuera del controller, se conservan las dos pausas por iteración y se pierde el login: más lento que hoy.

También verificó `stats.byLabel("Login").samplesCount()` y `stats.labels()` (devolvió `[Checkout, AddToCart, Login]`).

Corroboración independiente: en la evidencia [08](08-reparto-csv.md), 12 iteraciones de un hilo dieron 12 logins.

## Cómo reproducirlo

Con el stub levantado en el puerto 8089 y las clases compiladas (`mvn test-compile`), desde la raíz del proyecto:

```java
// Exp.java (fuera del repo; classpath: target/test-classes + dependencias de test)
import static us.abstracta.jmeter.javadsl.JmeterDsl.*;
import com.equipo.perf.api.*;
import java.time.Duration;
import us.abstracta.jmeter.javadsl.core.TestPlanStats;
import us.abstracta.jmeter.javadsl.core.threadgroups.BaseThreadGroup.ThreadGroupChild;

public class Exp {
  static void run(String nombre, ThreadGroupChild... hijos) throws Exception {
    TestPlanStats s = testPlan(csvDataSet("data/users.csv"), httpDefaults().url("http://localhost:8089"),
        threadGroup().rampToAndHold(3, Duration.ofSeconds(1), Duration.ofSeconds(15)).children(hijos)).run();
    System.out.printf("%s login=%d cart=%d checkout=%d total=%d%n", nombre,
        s.byLabel("Login").samplesCount(), s.byLabel("AddToCart").samplesCount(),
        s.byLabel("Checkout").samplesCount(), s.overall().samplesCount());
  }
  public static void main(String[] a) throws Exception {
    Duration p = Duration.ofMillis(500);
    run("A", AuthApi.login(), threadPause(p), CartApi.addItem(), threadPause(p), CheckoutApi.checkout());
    run("B1", onceOnlyController(AuthApi.login(), threadPause(p)), CartApi.addItem(), threadPause(p), CheckoutApi.checkout());
    run("B2", onceOnlyController(AuthApi.login()), threadPause(p), CartApi.addItem(), threadPause(p), CheckoutApi.checkout());
  }
}
```

La decisión sobre qué modo adoptar está pendiente: ver la Nota 001.
