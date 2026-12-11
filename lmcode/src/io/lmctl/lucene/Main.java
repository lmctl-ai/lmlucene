/* SPDX-License-Identifier: Apache-2.0 */
package io.lmctl.lucene;

import io.lmctl.lmcode.*;
import java.nio.file.*;
import java.util.*;

public final class Main {
  private static final String USAGE =
      "lmlucene --version | --schema | --lmcode-schema [--json] | --lmcode-signatures | --lmcode FILE | run"
          + " --program FILE [--dryrun] [--readonly]";

  public static String cliSchema() {
    return Host.json(
        Map.of(
            "schema",
            "cli.schema.v1",
            "tool",
            "lmlucene",
            "version",
            "0.1.0",
            "policy",
            Map.of("dryrun", true, "readonly", true),
            "inputs",
            List.of("flags", "json"),
            "operations",
            List.of(
                Map.of(
                    "name",
                    "run",
                    "access",
                    "write",
                    "description",
                    "Execute trusted lmcode bytecode against Lucene; may modify indexes and files."
                        + " Dry-run verifies loading without executing the body or rules.",
                    "params",
                    List.of(
                        Map.of(
                            "name",
                            "program",
                            "type",
                            "string",
                            "description",
                            "Path to a DSLB v6 program"))))));
  }

  public static void main(String[] args) {
    System.exit(run(args));
  }

  public static int run(String[] args) {
    String phase = "load";
    try (Host host = new Host()) {
      if (Arrays.equals(args, new String[] {"--version"})) {
        System.out.println("lmlucene " + BuildInfo.VERSION + " (Lucene 10.5.2; DSLB v6)");
        return 0;
      }
      if (Arrays.equals(args, new String[] {"--help"})) {
        System.out.println(USAGE);
        return 0;
      }
      if (Arrays.equals(args, new String[] {"--schema"})
          || Arrays.equals(args, new String[] {"--cli-schema"})
          || Arrays.equals(args, new String[] {"--cli-schema", "--json"})) {
        System.out.println(cliSchema());
        return 0;
      }
      if (Arrays.equals(args, new String[] {"--lmcode-schema"})
          || Arrays.equals(args, new String[] {"--lmcode-schema", "--json"})) {
        System.out.write(host.schema());
        return 0;
      }
      if (Arrays.equals(args, new String[] {"--lmcode-signatures"})) {
        host.registry.signatures().forEach(System.out::println);
        return 0;
      }
      if (args.length == 3 && args[0].equals("--save-dslb")) {
        InvocationResults results;
        try {
          results = InvocationResults.fromCommand(List.of(args[2]));
        } catch (VmException e) {
          return Reports.failureFrame("cli", e);
        }
        try {
          results.select(0, host.registry, new ResultContract());
          if (!results.dry()) {
            Path target = Path.of(args[1]).toAbsolutePath();
            if (target.getParent() != null) Files.createDirectories(target.getParent());
            copyReplacing(Path.of(args[2]), target);
          }
          results.complete(0);
          return results.writeFrame(System.out);
        } catch (VmException e) {
          results.fail(0, "run", e);
          return results.writeFrame(System.out);
        } catch (Exception e) {
          results.fail(0, "run", VmException.host(Objects.toString(e.getMessage(), e.getClass().getSimpleName())));
          return results.writeFrame(System.out);
        }
      }
      boolean dry = false, readonly = false;
      String file = null;
      if (args.length == 2 && args[0].equals("--lmcode")) file = args[1];
      else if (args.length > 0 && args[0].equals("run")) {
        for (int i = 1; i < args.length; i++) {
          if (args[i].equals("--program") && file == null && i + 1 < args.length) file = args[++i];
          else if ((args[i].equals("--input-json") || args[i].equals("--input-file"))
              && file == null
              && i + 1 < args.length) {
            boolean fromFile = args[i].equals("--input-file");
            String input = args[++i];
            try {
              Map<String, Object> document =
                  Json.object(Json.parse(fromFile ? Files.readString(Path.of(input)) : input));
              if (!document.keySet().equals(Set.of("op", "params"))
                  || !"run".equals(document.get("op")))
                throw new IllegalArgumentException("expected op run and params");
              Map<String, Object> params = Json.object(document.get("params"));
              if (!params.keySet().equals(Set.of("program"))
                  || !(params.get("program") instanceof String))
                throw new IllegalArgumentException("expected one string parameter: program");
              file = (String) params.get("program");
            } catch (Exception e) {
              System.out.println(
                  errorJson(
                      "cli",
                      new VmException("CLI_USAGE", "invalid JSON input: " + e.getMessage())));
              return 2;
            }
          } else if (args[i].equals("--dryrun") && !dry) dry = true;
          else if (args[i].equals("--readonly") && !readonly) readonly = true;
          else {
            file = null;
            break;
          }
        }
      }
      if (file == null) {
        System.out.println(errorJson("cli", new VmException("CLI_USAGE", USAGE)));
        return 2;
      }
      if (readonly) {
        System.out.println(
            errorJson(
                "policy",
                new VmException(
                    "READONLY",
                    "run executes arbitrary trusted bytecode and is classified as write")));
        return 3;
      }
      byte[] bytes = Files.readAllBytes(Path.of(file));
      host.registry.checkSchemaSignatures(host.schema());
      Program program = Program.load(bytes, host.schema(), host.registry);
      host.attach(bytes);
      if (dry) return ok("{\"dryrun\":true,\"validated\":true}");
      phase = "run";
      program.run(new Context(), host.registry);
      // Close before reporting success, so cleanup errors cannot produce a second result line.
      host.close();
      return ok(host.result());
    } catch (VmException e) {
      return error(phase, e);
    } catch (Exception e) {
      return error(
          phase,
          new VmException(
              phase.equals("load") ? "LOAD_IO" : "RUN_HOST",
              Objects.toString(e.getMessage(), e.getClass().getSimpleName())));
    }
  }

  private static void printlnLf(String line) {
    byte[] b = (line + "\n").getBytes( java.nio.charset.StandardCharsets.UTF_8);
    System.out.write(b, 0, b.length);
    System.out.flush();
  }

  private static int ok(String resultJson) {
    printlnLf("{\"ok\": true, \"result\": " + resultJson + "}");
    return 0;
  }

  private static String errorJson(String phase, VmException e) {
    return "{\"ok\": false, \"phase\": "
        + Reports.escape(phase)
        + ", \"code\": "
        + Reports.escape(e.code)
        + ", \"message\": "
        + Reports.escape(e.getMessage())
        + (e.line == null ? "" : ", \"line\": " + e.line + (e.column == null ? "" : ", \"column\": " + e.column))
        + "}";
  }

  private static int error(String phase, VmException e) {
    printlnLf(errorJson(phase, e));
    return e.code.equals("APP_FAIL") ? 4 : 3;
  }

  /** Replace-copy that tolerates transient Windows sharing violations on an existing target. */
  private static void copyReplacing(Path source, Path target) throws java.io.IOException {
    java.io.IOException last = null;
    for (int attempt = 0; attempt < 5; attempt++) {
      try {
        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
        return;
      } catch (java.io.IOException e) {
        last = e;
        try {
          Thread.sleep(200);
        } catch (InterruptedException ie) {
          Thread.currentThread().interrupt();
          break;
        }
      }
    }
    try {
      Files.write(target, Files.readAllBytes(source));
    } catch (java.io.IOException e) {
      e.addSuppressed(last);
      throw e;
    }
  }
}
