import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Genera stub/mappings/login.json y stub/mappings/cart.json a partir de data/users.csv.
 *
 * <pre>
 *   java scripts/GenerarMappings.java            # escribe los archivos
 *   java scripts/GenerarMappings.java --check    # no escribe; sale con código 1 si están desactualizados
 *   java scripts/GenerarMappings.java [--check] ruta/users.csv ruta/mappings
 * </pre>
 *
 * Requiere solo un JDK 17 o superior (modo de archivo fuente único).
 * checkout.json y orders.json son fijos y no se generan.
 */
public class GenerarMappings {

  private static final String AUTH_REGEX = "Bearer (?!\\$\\{).+";

  public static void main(String[] args) throws IOException {
    boolean check = false;
    List<String> pos = new ArrayList<>();
    for (String a : args) {
      if (a.equals("--check")) {
        check = true;
      } else {
        pos.add(a);
      }
    }
    Path csv = Path.of(pos.size() > 0 ? pos.get(0) : "data/users.csv");
    Path outDir = Path.of(pos.size() > 1 ? pos.get(1) : "stub/mappings");

    List<Map<String, String>> rows = readCsv(csv);
    Map<String, String> files = new LinkedHashMap<>();
    files.put("login.json", login(rows));
    files.put("cart.json", cart(rows));

    boolean desactualizado = false;
    for (Map.Entry<String, String> e : files.entrySet()) {
      Path target = outDir.resolve(e.getKey());
      String actual = Files.exists(target) ? Files.readString(target, StandardCharsets.UTF_8) : null;
      boolean igual = e.getValue().equals(actual);
      if (check) {
        System.out.println((igual ? "OK             " : "DESACTUALIZADO ") + target);
        desactualizado |= !igual;
      } else {
        Files.createDirectories(outDir);
        Files.writeString(target, e.getValue(), StandardCharsets.UTF_8);
        System.out.println((igual ? "sin cambios    " : "escrito        ") + target);
      }
    }
    if (check && desactualizado) {
      System.err.println("Los mappings no coinciden con " + csv + ". Ejecuta: java scripts/GenerarMappings.java");
      System.exit(1);
    }
  }

  static List<Map<String, String>> readCsv(Path csv) throws IOException {
    List<String> lines = Files.readAllLines(csv, StandardCharsets.UTF_8).stream()
        .filter(l -> !l.isBlank()).collect(Collectors.toList());
    if (lines.size() < 2) {
      throw new IllegalStateException("El CSV " + csv + " necesita encabezado y al menos una fila.");
    }
    String[] header = lines.get(0).split(",", -1);
    for (String col : new String[] {"USER", "PASS", "SKU"}) {
      if (!List.of(header).contains(col)) {
        throw new IllegalStateException("Falta la columna " + col + " en " + csv);
      }
    }
    List<Map<String, String>> rows = new ArrayList<>();
    for (int i = 1; i < lines.size(); i++) {
      String[] v = lines.get(i).split(",", -1);
      if (v.length != header.length) {
        throw new IllegalStateException(
            "La fila " + (i + 1) + " de " + csv + " no tiene " + header.length + " columnas.");
      }
      Map<String, String> row = new LinkedHashMap<>();
      for (int c = 0; c < header.length; c++) {
        String val = v[c].trim();
        if (val.isEmpty() || val.contains("\"") || val.contains("\\")) {
          throw new IllegalStateException(
              "Valor no soportado en la fila " + (i + 1) + ", columna " + header[c].trim());
        }
        row.put(header[c].trim(), val);
      }
      rows.add(row);
    }
    return rows;
  }

  static String login(List<Map<String, String>> rows) {
    List<String> maps = new ArrayList<>();
    for (Map<String, String> r : rows) {
      maps.add(obj(
          "name", str("POST /api/login (" + r.get("USER") + ")"),
          "priority", "1",
          "request", obj(
              "method", str("POST"),
              "urlPath", str("/api/login"),
              "bodyPatterns", arr(
                  obj("matchesJsonPath", obj("expression", str("$.user"), "equalTo", str(r.get("USER")))),
                  obj("matchesJsonPath", obj("expression", str("$.pass"), "equalTo", str(r.get("PASS")))))),
          "response", jsonResponse(200, obj("token", str("stub-token-ficticio-123")))));
    }
    maps.add(obj(
        "name", str("POST /api/login (credenciales fuera de users.csv)"),
        "priority", "5",
        "request", obj("method", str("POST"), "urlPath", str("/api/login")),
        "response", jsonResponse(401, obj("error", str("Credenciales inválidas")))));
    return pretty(obj("mappings", arr(maps.toArray(new String[0]))));
  }

  static String cart(List<Map<String, String>> rows) {
    String skus = rows.stream().map(r -> regexEscape(r.get("SKU"))).collect(Collectors.joining("|"));
    String auth = obj("Authorization", obj("matches", str(AUTH_REGEX)));
    return pretty(obj("mappings", arr(
        obj("name", str("POST /api/cart (autorizado, SKU del CSV)"),
            "priority", "1",
            "request", obj("method", str("POST"), "urlPath", str("/api/cart"), "headers", auth,
                "bodyPatterns", arr(obj("matchesJsonPath",
                    obj("expression", str("$.sku"), "matches", str("(" + skus + ")"))))),
            "response", jsonResponse(200, obj("cartId", str("cart-1"), "items", "1"))),
        obj("name", str("POST /api/cart (autorizado, SKU inválido)"),
            "priority", "3",
            "request", obj("method", str("POST"), "urlPath", str("/api/cart"), "headers", auth),
            "response", jsonResponse(400, obj("error", str("SKU fuera de users.csv")))),
        obj("name", str("POST /api/cart (sin token)"),
            "priority", "5",
            "request", obj("method", str("POST"), "urlPath", str("/api/cart")),
            "response", jsonResponse(401, obj("error", str("Falta Authorization: Bearer <token>")))))));
  }

  private static String jsonResponse(int status, String body) {
    return obj("status", String.valueOf(status),
        "headers", obj("Content-Type", str("application/json")),
        "jsonBody", body);
  }

  // JSON mínimo: se arma como texto compacto y luego se indenta.

  private static String str(String s) {
    StringBuilder b = new StringBuilder("\"");
    for (char c : s.toCharArray()) {
      if (c == '"') {
        b.append("\\\"");
      } else if (c == '\\') {
        b.append("\\\\");
      } else {
        b.append(c);
      }
    }
    return b.append('"').toString();
  }

  private static String obj(String... kv) {
    List<String> parts = new ArrayList<>();
    for (int i = 0; i < kv.length; i += 2) {
      parts.add(str(kv[i]) + ":" + kv[i + 1]);
    }
    return "{" + String.join(",", parts) + "}";
  }

  private static String arr(String... items) {
    return "[" + String.join(",", items) + "]";
  }

  private static String regexEscape(String s) {
    return s.replaceAll("([\\\\.\\[\\]{}()*+?^$|])", "\\\\$1");
  }

  /** Indenta con 2 espacios un JSON compacto, sin tocar el contenido de las cadenas. */
  static String pretty(String json) {
    StringBuilder out = new StringBuilder();
    int depth = 0;
    boolean inStr = false;
    for (int i = 0; i < json.length(); i++) {
      char c = json.charAt(i);
      if (inStr) {
        out.append(c);
        if (c == '\\') {
          out.append(json.charAt(++i));
        } else if (c == '"') {
          inStr = false;
        }
        continue;
      }
      if (c == '"') {
        inStr = true;
        out.append(c);
      } else if (c == '{' || c == '[') {
        out.append(c);
        char next = json.charAt(i + 1);
        if (next == '}' || next == ']') {
          out.append(next);
          i++;
        } else {
          depth++;
          out.append('\n').append("  ".repeat(depth));
        }
      } else if (c == '}' || c == ']') {
        depth--;
        out.append('\n').append("  ".repeat(depth)).append(c);
      } else if (c == ',') {
        out.append(",\n").append("  ".repeat(depth));
      } else if (c == ':') {
        out.append(": ");
      } else {
        out.append(c);
      }
    }
    return out.append('\n').toString();
  }
}
