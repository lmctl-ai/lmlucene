# AGENTS.md

lmlucene: Apache Lucene 10.5.2 source plus the lmcode host and example gallery in `lmcode/`.

- Durable memory: start at [durable-memory/index.md](durable-memory/index.md) (overview, build/test, native release gate, status).
- Build and test: `./lmcode/test.sh`; native build/test: `python lmcode/build.py` then `python lmcode/build-native.py`.
- CI: `.github/workflows/release.yml` builds and tests natively on five platforms (linux x64/arm64, macOS x64/arm64, Windows x64).
- Never commit secrets. Do not modify upstream Lucene sources for integration work.
