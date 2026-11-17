# Standard REST & Stateless CLI Interfaces (`lmcode_std_v3` 226 Signatures)

## Summary

- `lmcode/sdk.lock` and `lmcode/vendor/lmcode-java` are synced to `lmctl-ai/lmcode-java` commit `a61bd716a1ccd245211ae244d6b78f505d245210`, and `.github/workflows/release.yml` pins `@lmctl-ai/lmctl@0.2.482`.
- Both the primary `Host` registry and the SAM callback registry (`new Host(true)`) use `new Registry()`, registering all 226 canonical `lmcode_std_v3` signatures (`rest_config`, `rest_route`, `rest_serve`, `rest_stop`, `rest_cli`, `RestExchange.*`) so `--lmcode-signatures` matches `lmscript --lmcode-signatures lmcode/lucene.dsl.json` exactly.
- Standard REST and CLI interfaces (`RestGet`..`RestOptions`, `RestHandler`, `CliCommand`, `CliOption`), `:param` / `{param}` route placeholders, `rest_config`, and `rest_cli(argv)` work inside `_lmcode_` programs with full access to Lucene indexing and search operations via `Program.callIsolated()`.
- `lmcode/tests/integration.py` verifies `CliOption`, `CliCommand`, `RestGet` (`:param`), `rest_config("prefix", "/api")`, and `rest_cli` executing Lucene index and search queries.
