# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Doc View is an IntelliJ IDEA plugin (plugin ID: 15305) that generates Markdown API documentation from Java source code. It supports Spring MVC controllers, Dubbo services, and plain POJOs, with upload integration to YApi, ShowDoc, and YuQue.

Platform target: IntelliJ Ultimate 2026.3, built against the local IDEA installation. Java 25.

## Commands

```bash
# Launch sandbox IDE with plugin loaded (primary development loop)
./gradlew runIde

# Build distributable ZIP under build/distributions/
./gradlew buildPlugin

# Full compile + verification
./gradlew build

# Clean
./gradlew clean
```

Automated unit/PSI/UI/transport contract tests run with `./gradlew test`. Constant resolution and collection content regression tests also run in this suite. Some older Swing main programs remain manual exploratory tools. Use a locally installed JDK 25; do not hardcode a personal JDK path in Gradle properties.

Plugin version is pinned to `1.99.99` in `gradle.properties` to prevent marketplace auto-update from overwriting local builds.

## Architecture

### Document Generation Pipeline

The core flow crosses many packages and is the main thing to understand:

```
Right-click on class/method
  → action/AbstractAction (validates PSI context: not enum/annotation)
  → action/PreviewAction or upload/YApiUploadAction etc.
  → service/DocViewService.getInstance(project, psiClass)
      detects framework (priority order): Feign → Dubbo → Spring → POJO
      returns matching impl
  → impl.buildDoc(psiClass, psiMethod?) → List<CodeDocument>
  → DocumentTemplateModel wraps CodeDocument
  → VelocityUtils.convert(template, templateModel) → Markdown string
  → PreviewForm popup  OR  upload service → external platform API
```

### Framework Detection & Service Impls

`DocViewService.getInstance()` uses static utility checks to select the right parser:
- `FeignPsiUtil.isFeignClass()` → `SpringDocViewServiceImpl` (Feign treated as Spring variant)
- `DubboPsiUtils.isDubboClass()` → `DubboDocViewServiceImpl`
- `SpringPsiUtils.isSpringClass()` → `SpringDocViewServiceImpl`
- `PojoUtils.isPojoClass()` → `PojoDocViewServiceImpl`

Each impl's `buildDoc()` uses PSI utility classes to extract annotations, types, and JavaDoc.

### Key DTOs

- **`CodeDocument`** — the central document model: HTTP path/method, headers (`List<RequestHeader>`), request/response body trees (`SchemaNode`), URL params (`List<RequestParameter>`), framework type
- **`SchemaNode`** — recursive tree node representing a nested parameter; `buildBodyDataList()` flattens it for Markdown table rendering
- **`DocumentTemplateModel`** — Velocity template context wrapping a `CodeDocument`; provides all getter methods referenced in templates

### PSI Extraction Utils

| Util | Responsibility |
|------|---------------|
| `SpringPsiUtils` | Extract `@RequestMapping`, HTTP method, path from Spring annotations |
| `DubboPsiUtils` | Detect `@DubboService`, extract RPC method signatures |
| `ParamPsiUtils` | Recursively resolve `PsiType` → `SchemaNode` tree (handles generics, collections, maps) |
| `CustomPsiCommentUtils` | Extract JavaDoc `@param`/`@return`/`@see`/`@link` tags |
| `VelocityUtils` | Render Velocity template string → Markdown |

### Source Metadata

Use standard JavaDoc text/tags, Swagger/OpenAPI and Validation/Spring annotation metadata. Proprietary Doc View JavaDoc tags are not read, generated or configurable. Do not reintroduce source-tag settings or parser fallbacks. `${DocView.*}` expressions are template-context variables, not source tags; JSON5, cURL, version metadata and parameter-list variables remain supported.

### Velocity Templates

Templates for Spring, Dubbo, and POJO are stored in `config/TemplateSettings` (project-scoped, user-customizable). `DocumentTemplateModel` exposes all fields that templates reference. When modifying what appears in generated docs, change both the `DocumentTemplateModel` getters and the default templates in `TemplateSettings`.

### Upload Integration

Three-layer separation: Action → Service → Facade:
```
*UploadAction → DocViewUploadService
  → YApiServiceImpl / ShowDocServiceImpl / YuQueServiceImpl  (maps CodeDocument → platform DTO)
  → YApiFacadeServiceImpl / ShowDocFacadeServiceImpl / YuQueFacadeServiceImpl  (HTTP calls)
```

Platform credentials live in project-scoped `YApiSettings`, `ShowDocSettings`, `YuQueSettings` and persist to their existing `.idea` XML files. Do not use PasswordSafe or migrate from the OS credential store. Password fields are masked, Reset reloads saved values, and applying an empty field clears it.

### Tool Window

`DocViewToolWindowFactory` creates the right-side panel on IDE startup. It builds a tree: Module → Class → Method nodes, each caching their `CodeDocument` objects. `WindowClearAction` invalidates the cache. The window independently re-runs the detection+build pipeline when refreshed.

### Source Read-only Boundary

Document rendering, export, and draft edits read business source files. Committing a writable description cell or regenerating a field in Doc Editor writes that field to source. Required flags are read-only results of the parser. Source-less rows support Markdown drafts. Copy JSON retains its existing type structure and example output. The explicit Source Comments actions and Preview confirmation, and Doc Editor field and class actions can update standard source documentation. Preview writeback changes only the selected Javadoc description or parameter tag and checks the file modification stamp. Parsing and template preview read metadata without adding proprietary source tags.

### Settings Persistence

Two scopes:
- **Application-level** (`ApplicationSettings`): shared across projects
- **Project-level** (`Settings`, `TemplateSettings`, `YApiSettings`, etc.): per-project, stored in `.idea/`

Each settings class has a paired `*Configurable` (UI) and `*Form` (Swing form) class.


### IntelliJ plugin integrations

`integration.intellij.httpclient` extends the native HTTP Client. Its `core` package handles JSON5 conversion, and `spring` integrates the Spring Web controller gutter. `integration.intellij.mcp` exposes Doc View operations through the IDE's MCP Server. Each adapter is registered by its optional descriptor in `META-INF`.

`META-INF/doc-view-http-client.xml` is loaded through an optional `com.jetbrains.restClient` dependency. Preserve Doc View's main plugin ID. JSON5 conversion is shared by native Run/Run All and the native toolbar cURL action; it never rewrites HTTP source documents. The feature is validated on IDEA 2026.3 only. See `docs/user-guide/http-json5.md` for limits and tests.
