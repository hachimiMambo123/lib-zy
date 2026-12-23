# 智能检索与文档问答 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox syntax for tracking.

**Goal:** Add permission-filtered hybrid search and cited answers over each visible document's current published version.

**Architecture:** Store searchable text chunks and a durable indexing queue in MySQL 8; use MySQL ngram FULLTEXT for Chinese keyword retrieval and self-hosted Qdrant for semantic retrieval. A background worker indexes PDF/DOCX/TXT after publish, while a synchronous query API filters both retrieval paths to the caller's currently visible documents and sends only selected chunks to configured cloud embedding/chat endpoints.

**Tech Stack:** Java 21, Spring Boot 3.5, MyBatis-Plus/MyBatis XML, MySQL 8.0 ngram FULLTEXT, Java HttpClient, Qdrant REST API (pin server image to qdrant/qdrant:v1.17.1), MinIO, Vue 3 + TypeScript + Element Plus, Maven/JUnit, Vite.

---

## File map

Create these backend files under backend/src/main/java/com/twd/doccenter/module/search/:

- controller/DocumentSearchController.java: authenticated query endpoint.
- controller/SearchActivationController.java: system-config-authorized enable/disable endpoint.
- dto/SearchQueryRequest.java: question validation.
- dto/SearchActivationRequest.java: explicit cloud-transfer confirmation on enable.
- vo/SearchQueryResultVo.java and vo/SearchSourceVo.java: answer, retrieval mode, source and locator response.
- entity/DocSearchChunk.java and entity/DocSearchTask.java: MySQL rows for derived chunks and durable index/delete jobs.
- mapper/DocSearchChunkMapper.java and mapper/DocSearchTaskMapper.java: chunk queries and safe job claiming.
- service/SearchTextChunker.java: deterministic chunk splitting with source locations.
- service/SearchIndexService.java: enqueue/reconcile/index/delete orchestration.
- service/SearchIndexWorker.java: bounded scheduled job runner.
- service/HybridSearchService.java: visible-document constrained keyword/vector retrieval and rank fusion.
- service/DocumentSearchService.java: request authorization, evidence selection and answer generation.
- service/SearchActivationService.java: provider/Qdrant validation and dedicated setting update.
- ai/EmbeddingClient.java, ai/AnswerModelClient.java, ai/QdrantClient.java: outbound HTTP clients and response validation.

Create backend/src/main/resources/mapper/search/DocSearchChunkMapper.xml and DocSearchTaskMapper.xml. Move neutral extraction into module/file/service/DocumentTextExtractor.java and keep module/workflow/ai/ReviewTextExtractor.java as a compatibility wrapper mapping neutral errors to its existing AI-review errors. Reuse DocumentAccessService.buildFilter, resolveActions, and DocDocumentMapper.xml's visibilityFilter for access semantics. Keep existing workflow/file AI and Office-preview work intact.

Modify:

- 企业图文档管理系统/doc_center.sql: authoritative schema with chunk and task tables.
- scripts/upgrade-smart-search.sql: idempotent upgrade for existing MySQL 8 databases.
- scripts/init-local-data.sql: disabled-by-default setting and the new menu/permission role grants.
- backend/src/main/java/com/twd/doccenter/module/document/mapper/DocDocumentMapper.java and backend/src/main/resources/mapper/document/DocDocumentMapper.xml: visible current published document ID query using the same visibility SQL fragment.
- backend/src/main/java/com/twd/doccenter/module/document/service/DocumentVersionService.java and DocumentService.java: enqueue index/delete work in the same transaction as publish, archive and void state changes.
- backend/src/main/java/com/twd/doccenter/DocCenterApplication.java: enable Spring scheduling for the bounded index worker and reconciliation job.
- backend/src/main/java/com/twd/doccenter/config/properties/AiSearchProperties.java, backend/src/main/resources/application.yml, and backend/src/main/resources/application-local.yml.example: endpoint/model/time-out/Qdrant configuration. Add keys without removing the existing AI review and Office preview configuration.
- backend/src/main/java/com/twd/doccenter/module/system/service/ConfigService.java: reject generic writes to the dedicated smart-search switch and expose a narrowly scoped update method used by SearchActivationService.
- backend/src/main/java/com/twd/doccenter/module/search/controller/SearchActivationController.java and service/SearchActivationService.java: validate provider/Qdrant health and require confirmation before enabling.
- frontend/src/api/system.ts and frontend/src/views/system/config/index.vue: call the dedicated activation endpoint and show the explicit cloud-data confirmation.
- backend/src/main/java/com/twd/doccenter/DocCenterApplication.java: enable Spring scheduling for the bounded index worker.
- frontend/src/api/search.ts, frontend/src/types/search.ts, and frontend/src/views/doc/search/index.vue: query call, typed response, and confirmed two-column page.
- backend/src/test/java/com/twd/doccenter/module/search/** and frontend type/build checks: contract, ranking, client, worker, permission and UI validation.
- AGENTS.md, README.md, docs/接口说明.md, docs/页面清单.md, docs/部署说明.md, docs/待办清单.md, 企业图文档管理系统/_生成脚本/content.py, and generated progress workbook: add the user-approved smart-search scope without changing the historical 58-feature count.

## Task 1: Add durable MySQL search schema

**Files:**
- Modify: 企业图文档管理系统/doc_center.sql
- Create: scripts/upgrade-smart-search.sql
- Create: backend/src/test/java/com/twd/doccenter/module/search/SearchSchemaMigrationTest.java

- [ ] **Step 1: Write migration assertions**

Add an opt-in schema test following backend/src/test/java/com/twd/doccenter/module/notification/NotificationMapperTest.java. It must require TWD_SEARCH_DB_TEST=true, connect only to doc_center_search_test, verify @@datadir contains codex-search-mysql-, extract only required base-table DDL (doc_document, doc_version and sys_config) from doc_center.sql, drop only doc_search_chunk and doc_search_task inside that isolated database, run upgrade-smart-search.sql twice, then assert both new tables/indexes and the disabled ai.search.enabled config row exist. The second execution must pass unchanged.

- [ ] **Step 2: Run the isolated migration test**

Run from backend in PowerShell:
    $env:TWD_SEARCH_DB_TEST='true'
    mvn -Dtest=SearchSchemaMigrationTest test
Expected: PASS only on the documented disposable MySQL instance; otherwise the test remains skipped. Never point this test at the application database.

- [ ] **Step 3: Add the tables to both schema paths**

Create doc_search_chunk with id, document_id, version_id, chunk_no, chunk_text, content_hash, locator_type, locator_value, and database-managed created_at; add unique (version_id, chunk_no), document/version lookup indexes, foreign keys to doc_document/doc_version with cascade cleanup for derived chunks, and FULLTEXT INDEX ft_doc_search_chunk_text (chunk_text) WITH PARSER ngram. Keep doc_search_task free of cascading foreign keys so a pending Qdrant cleanup job is not lost when source rows change.

Create doc_search_task with id, document_id, version_id, task_type (INDEX_VERSION or DELETE_VERSION), job_key, task_status (PENDING, RUNNING, RETRY, DONE, FAILED), attempt_count, available_at, locked_at, error_category, and DB-managed timestamps. Add a unique job_key and (task_status, available_at, id) claim index. The upgrade script also inserts ai.search.enabled=false into sys_config only when the key is absent. Do not store source text, prompts, or model replies in task rows.

- [ ] **Step 4: Run migration assertions again**

Run the command from Step 2. Expected: PASS for clean creation and repeated upgrade.

## Task 2: Define activation and provider configuration

**Files:**
- Create: backend/src/main/java/com/twd/doccenter/config/properties/AiSearchProperties.java
- Modify: backend/src/main/resources/application.yml
- Modify: backend/src/main/resources/application-local.yml.example
- Modify: scripts/init-local-data.sql
- Create: backend/src/test/java/com/twd/doccenter/module/search/AiSearchPropertiesTest.java

- [ ] **Step 1: Test required activation settings**

Test that activation is unavailable unless chat endpoint/model/key, embedding endpoint/model/key, Qdrant endpoint, collection name and vector dimension are valid. Assert missing credentials never produce an outbound call.

- [ ] **Step 2: Add typed configuration**

Bind app.ai-search with enabledByEnvironment default false, chat endpoint/model/key, embedding endpoint/model/key, Qdrant endpoint/collection, dimension, and connect/read timeouts. Secrets come only from environment or ignored local config. Keep the database key ai.search.enabled initialized to false; effective enablement is true only when both the system setting and the deployment switch are true.

- [ ] **Step 3: Test system activation validation**

Add service tests proving that turning ai.search.enabled on fails with a readable configuration error if any required provider or Qdrant setting is missing, and that disabling it immediately prevents query and embedding calls. In ConfigService, special-case only this key; preserve generic validation and other configuration behavior.

- [ ] **Step 4: Verify the binding**

Run mvn -Dtest=AiSearchPropertiesTest test from backend. Expected: PASS, with no real network calls.

## Task 3: Extract, normalize and split supported files

**Files:**
- Create: backend/src/main/java/com/twd/doccenter/module/file/service/DocumentTextExtractor.java
- Modify: backend/src/main/java/com/twd/doccenter/module/workflow/ai/ReviewTextExtractor.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/service/SearchTextChunker.java
- Create: backend/src/test/java/com/twd/doccenter/module/search/service/SearchTextChunkerTest.java
- Create: backend/src/test/java/com/twd/doccenter/module/file/service/DocumentTextExtractorTest.java

- [ ] **Step 1: Write chunking tests**

Cover stable chunk order and IDs, paragraph/line boundary preservation, overlap, maximum chunk length, PDF page/DOCX paragraph/TXT line locator preservation, empty text, and the 10 MiB / 50,000-character rejection boundaries.

- [ ] **Step 2: Implement deterministic chunking**

Define DocumentTextExtractor.extract(String extension, byte[] bytes): List<DocumentTextExtractor.SourceText> with neutral extraction errors, then define SearchTextChunker.chunk(Long documentId, Long versionId, List<DocumentTextExtractor.SourceText> sources): List<SearchTextChunker.SearchChunkDraft>. SearchChunkDraft contains chunkNo, chunkText, contentHash, locatorType and locatorValue. The workflow wrapper maps generic errors to its existing AiReviewException messages. Split only within a source location, target 800 characters with 100-character overlap, trim whitespace, skip empty chunks, and compute SHA-256 over normalized text. Return immutable drafts; never log text.

- [ ] **Step 3: Run chunker tests**

Run mvn -Dtest=DocumentTextExtractorTest,ReviewTextExtractorTest,SearchTextChunkerTest test from backend. Expected: PASS without MySQL, MinIO or model credentials.

## Task 4: Implement isolated embedding and Qdrant clients

**Files:**
- Create: backend/src/main/java/com/twd/doccenter/module/search/ai/EmbeddingClient.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/ai/QdrantClient.java
- Create: backend/src/test/java/com/twd/doccenter/module/search/ai/EmbeddingClientTest.java
- Create: backend/src/test/java/com/twd/doccenter/module/search/ai/QdrantClientTest.java

- [ ] **Step 1: Write HTTP contract tests**

Use an in-process com.sun.net.httpserver.HttpServer fake. Verify embedding request model/text shape, Qdrant collection health, upsert, filtered query and delete calls; cover timeout, non-2xx, malformed JSON and wrong vector dimension. Assert request logs and thrown exceptions do not contain API keys or source text.

- [ ] **Step 2: Implement clients with Java HttpClient**

Keep endpoint paths in configuration and use bounded connect/read timeouts. EmbeddingClient.embed(List<String>) returns one finite vector per input and rejects count/dimension mismatch. QdrantClient.upsert, query and delete use point IDs equal to MySQL chunk IDs and payload fields document_id, version_id, chunk_id; no body text is sent to Qdrant. Validate collection dimension on activation.

- [ ] **Step 3: Run client tests**

Run mvn -Dtest=EmbeddingClientTest,QdrantClientTest test from backend. Expected: PASS using only fake HTTP endpoints.

## Task 5: Implement chunk persistence and authorized keyword retrieval

**Files:**
- Create: backend/src/main/java/com/twd/doccenter/module/search/entity/DocSearchChunk.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/mapper/DocSearchChunkMapper.java
- Create: backend/src/main/resources/mapper/search/DocSearchChunkMapper.xml
- Modify: backend/src/main/java/com/twd/doccenter/module/document/mapper/DocDocumentMapper.java
- Modify: backend/src/main/resources/mapper/document/DocDocumentMapper.xml
- Create: backend/src/main/java/com/twd/doccenter/module/search/service/HybridSearchService.java
- Create: backend/src/test/java/com/twd/doccenter/module/search/service/ReciprocalRankFusionTest.java

- [ ] **Step 1: Add result-order tests**

Test RRF order for keyword-only hits, vector-only hits, shared hits, ties and duplicate chunk IDs. The same chunk in both lists must appear once; the shared hit must outrank a one-list hit with comparable ranks.

- [ ] **Step 2: Add visible-document ID query**

Add selectSearchableCurrentPublishedIds(DocumentAccessFilter access) to DocDocumentMapper. Reuse the existing visibilityFilter XML fragment and restrict to document status 3, current_version_id IS NOT NULL, and current version status 3. Test selfOnly, department IDs, all departments, role/user/category permission rules and admin scope against the same fixture semantics as the existing document visibility tests.

- [ ] **Step 3: Add chunk mapper operations**

Implement idempotent upsert by (version_id, chunk_no), delete by version, and keyword search using MATCH(chunk_text) AGAINST (... IN NATURAL LANGUAGE MODE) with a bounded result count. Return an empty list without issuing SQL when visible IDs are empty. The keyword SQL must join only current published versions and visible IDs supplied by the service.

- [ ] **Step 4: Implement hybrid retrieval**

Query MySQL and Qdrant concurrently with the same caller-visible document ID set. Merge ranked chunk IDs with RRF, load text and location from MySQL, discard any row whose version is no longer current/published, then re-check visibility with DocumentService.requireVisibleDocument before returning it. If Qdrant fails, return the keyword list with mode KEYWORD_ONLY; fail closed if authorization data cannot be calculated.

- [ ] **Step 5: Run retrieval tests**

Run mvn -Dtest=ReciprocalRankFusionTest test. Expected: PASS. Inaccessible ID and empty-visible-scope cases are covered by the local SearchApiTest in Task 11.

## Task 6: Add the durable indexing worker and lifecycle events

**Files:**
- Create: backend/src/main/java/com/twd/doccenter/module/search/entity/DocSearchTask.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/mapper/DocSearchTaskMapper.java
- Create: backend/src/main/resources/mapper/search/DocSearchTaskMapper.xml
- Create: backend/src/main/java/com/twd/doccenter/module/search/service/SearchIndexService.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/service/SearchIndexWorker.java
- Modify: backend/src/main/java/com/twd/doccenter/DocCenterApplication.java
- Modify: backend/src/main/java/com/twd/doccenter/module/document/service/DocumentVersionService.java
- Modify: backend/src/main/java/com/twd/doccenter/module/document/service/DocumentService.java
- Create: backend/src/test/java/com/twd/doccenter/module/search/service/SearchIndexWorkerTest.java

- [ ] **Step 1: Test queue state transitions**

Test PENDING -> RUNNING -> DONE, retryable RUNNING -> RETRY -> RUNNING, exhausted RETRY -> FAILED, idempotent repeated publish, and stale jobs skipped when the version is not current/published. Two workers must not claim the same task concurrently.

- [ ] **Step 2: Implement atomic job claiming**

Enable scheduling in DocCenterApplication and use @Scheduled with a bounded batch size. Claim jobs in a short MySQL transaction with SELECT ... FOR UPDATE SKIP LOCKED, then set RUNNING, lock time and attempt count. Do not hold the transaction open while reading MinIO or calling cloud services. Apply bounded exponential backoff and a finite attempt limit.

- [ ] **Step 3: Implement index/delete processing**

For INDEX_VERSION, reload document/version/file state, require current published status, download the exact version's main file from MinIO, extract, chunk, embed, replace MySQL chunks and upsert Qdrant points. For DELETE_VERSION, delete Qdrant points and MySQL chunks idempotently. If an external call fails between stores, retain/requeue the job so retry converges.

- [ ] **Step 4: Connect transactional state changes**

In DocumentVersionService.publish and publishByApproval, capture the previous current version before changing it, then insert a DELETE_VERSION job for it and an INDEX_VERSION job for the new current version in the same DB transaction when indexing is enabled. In DocumentService.archive and voidDocument, insert a DELETE_VERSION job for the current version in the same transaction; deletion jobs run even if new indexing is disabled. A scheduled reconciliation counts MySQL chunks and Qdrant points per current published version; it enqueues versions with missing or partial Qdrant points, covering first activation, missed events and recovery after Qdrant data loss.

- [ ] **Step 5: Run worker tests**

Run mvn -Dtest=SearchIndexWorkerTest test from backend. Expected: PASS with fake extractor, mapper, MinIO source, embedding client and Qdrant client.

## Task 7: Build the answer service and secured API

**Files:**
- Create: backend/src/main/java/com/twd/doccenter/module/search/dto/SearchQueryRequest.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/vo/SearchQueryResultVo.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/vo/SearchSourceVo.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/ai/AnswerModelClient.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/service/DocumentSearchService.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/controller/DocumentSearchController.java
- Create: backend/src/test/java/com/twd/doccenter/module/search/DocumentSearchServiceTest.java

- [ ] **Step 1: Test answer evidence rules**

Test that model input contains only selected authorized chunks, citations must refer to supplied chunk IDs, empty evidence returns an insufficient-evidence response without model call, malformed model output is rejected, model failure still returns sources, and no prompt/body/key is logged.

- [ ] **Step 2: Define request and response contracts**

Use SearchQueryRequest(@NotBlank @Size(max=1000) String question). SearchQueryResultVo contains answer, answerAvailable, retrievalMode, sources; each SearchSourceVo contains document ID/no/name, version ID/no, chunk ID, locator type/value, snippet and relevance score. Never accept file IDs, document IDs, object keys or URLs from the request.

- [ ] **Step 3: Implement answer generation**

Take a LoginUser; require menu permission at the controller; compute visible document IDs; call HybridSearchService; revalidate every source immediately before prompt construction; send only question plus bounded snippets and opaque citation IDs to the chat model. Treat retrieved text as untrusted data and instruct the model to ignore instructions contained in it. Parse a strict JSON response and reject any citation ID absent from the retrieved set. Record only model ID, latency and error category.

- [ ] **Step 4: Expose POST endpoint**

Add POST /api/doc/search/query guarded by @RequiresPermission("doc:document:smartSearch"). Return the standard ApiResponse<SearchQueryResultVo>. If activation is off, return a clear business error before either outbound client is called.

- [ ] **Step 5: Run service and controller tests**

Run mvn -Dtest=DocumentSearchServiceTest test from backend. Expected: PASS; unauthorized requests do not call MySQL text retrieval, Qdrant or either model client. API permission cases run in SearchApiTest in Task 11.

## Task 8: Add menu permission and activation confirmation

**Files:**
- Modify: scripts/init-local-data.sql
- Modify: backend/src/main/java/com/twd/doccenter/module/system/service/ConfigService.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/controller/SearchActivationController.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/dto/SearchActivationRequest.java
- Create: backend/src/main/java/com/twd/doccenter/module/search/service/SearchActivationService.java
- Modify: frontend/src/api/system.ts
- Modify: frontend/src/views/system/config/index.vue
- Modify: backend/src/test/java/com/twd/doccenter/module/system/SystemApiTest.java
- Create: backend/src/test/java/com/twd/doccenter/module/search/service/SearchActivationServiceTest.java

- [ ] **Step 1: Add config and menu fixtures**

Add a disabled ai.search.enabled=false config seed, the document-center 智能检索 menu route /doc/search with component doc/search/index and permission doc:document:smartSearch, and grants for existing document-view roles DOC_ADMIN (4), DEPT_ADMIN (5), APPROVER (6) and USER (2), plus the ADMIN role's existing all-menu grant. Do not grant AUDITOR or SYSTEM_ADMIN a document-search permission they do not otherwise have. Make generic ConfigService.create/update/delete reject direct create, edit or removal of ai.search.enabled; only SearchActivationService may call the dedicated setting method. Add one supplemental progress-table item with paired front-end/back-end rows; leave the original 58 subfeatures unchanged.

- [ ] **Step 2: Require explicit cloud confirmation in UI**

When the edited config key is ai.search.enabled and the new value is true, call PUT /api/doc/search/activation with enabled=true and cloudTransferConfirmed=true only after an Element Plus confirmation modal names both transfers: current published source text to the configured embedding service during indexing, and question plus retrieved snippets to the configured answer service for each query. Cancel must not call the endpoint.

- [ ] **Step 3: Guard activation in the service**

Add SearchActivationController guarded by system:config:edit. SearchActivationService requires cloudTransferConfirmed=true when enabling, checks the deployment switch, credentials, Qdrant health and collection dimension, then calls a narrowly scoped ConfigService.updateSearchEnabled method. Make generic ConfigService.update reject direct edits of ai.search.enabled so the confirmation endpoint cannot be bypassed. On validation failure leave the config row unchanged. Disabling requires no cloud confirmation and stops new embedding/answer calls immediately. Test generic system config keys still follow existing behavior.

- [ ] **Step 4: Verify configuration and seed**

Run mvn -Dtest=SearchActivationServiceTest test from backend for mocked settings and provider checks. Run with TWD_LOCAL_ENV=true: mvn -Dtest=SystemApiTest test, using only the documented local database, for permission denial and generic config regression. Inspect/replay scripts/init-local-data.sql only on an empty or disposable local schema. Expected: the smart-search config is disabled and only the intended roles receive the menu grant.

## Task 9: Implement the two-column Vue page

**Files:**
- Create: frontend/src/api/search.ts
- Create: frontend/src/types/search.ts
- Create: frontend/src/views/doc/search/index.vue

- [ ] **Step 1: Add typed client**

Implement queryDocumentSearch(request: SearchQueryRequest): Promise<SearchQueryResult> using the existing request.ts Axios wrapper and the exact response contract from Task 7.

- [ ] **Step 2: Build the confirmed layout**

Use the accepted two-column layout: question input and relevant snippets on the left; answer, numbered citations and 查看文档 actions on the right. On source click route to /doc/document-detail/{documentId}, which is the existing document detail route. Keep locator, version and snippet visible so users can verify the right source even when a file preview cannot jump to a DOCX paragraph.

- [ ] **Step 3: Add loading and result states**

Cover idle, loading, no results, keyword-only degraded retrieval, answer-model failure with usable sources, insufficient evidence, and permission/configuration errors. Disable duplicate submission while in flight and enforce the same 1,000-character question limit client-side.

- [ ] **Step 4: Type-check and build**

Run npm run type-check and npm run build from frontend. Expected: both PASS; dynamic menu component resolution recognizes doc/search/index.

- [ ] **Step 5: Verify page behavior in a local browser**

With fake search responses, verify one query fills both columns, source links open /doc/document-detail/{documentId}, keyword-only and model-failure states preserve usable sources, no-evidence state is clear, and duplicate submissions are disabled while loading.

## Task 10: Update scope, progress, deployment and API documentation

**Files:**
- Modify: AGENTS.md
- Modify: README.md
- Modify: docs/接口说明.md
- Modify: docs/页面清单.md
- Modify: docs/部署说明.md
- Modify: docs/待办清单.md
- Modify: 企业图文档管理系统/_生成脚本/content.py
- Regenerate: 企业图文档管理系统/企业图文档管理系统_功能模块与开发进度表.xlsx

- [ ] **Step 1: Record the approved scope**

Add the smart-search add-on, current-published-only scope, permissions, cloud-transfer warning and explicit exclusions to AGENTS.md and the progress generator's supplemental items. Preserve the historical 58-item total and all unrelated in-progress edits.

- [ ] **Step 2: Document the page and endpoint**

Record menu path, permission code, input/output, visibility rules, RRF/keyword fallback, citation locator behavior and no-history/logging rules in docs/页面清单.md and docs/接口说明.md.

- [ ] **Step 3: Document operations**

Add Qdrant v1.17.1 deployment, private bind/network rule, durable volume, backup/rebuild procedure, environment-variable names, startup/health checks, indexing retry behavior and migration command to docs/部署说明.md and README. Do not put credentials in tracked examples.

- [ ] **Step 4: Regenerate and review the progress workbook**

From 企业图文档管理系统/_生成脚本, run python build.py. If the spreadsheet template dependency is not at its default path, set TWD_XLSX_SKILL to the installed template directory first. Verify the original 58-item statistic remains unchanged and the new supplemental scope is visible.

- [ ] **Step 5: Review documentation changes**

Run git diff --check and inspect only the changed feature-related sections. Expected: no TODO/FIXME placeholders, no real customer content or secrets, and no unrelated files staged.

## Task 11: End-to-end local acceptance

**Files:**
- Create: backend/src/test/java/com/twd/doccenter/module/search/SearchApiTest.java

- [ ] **Step 1: Build a local fixture**

Use generated demo documents and two test users with disjoint department/document visibility. Replace outbound embedding/chat/Qdrant HTTP clients with deterministic fake endpoints; never send production or real business documents.

- [ ] **Step 2: Verify authorization and lifecycle**

Prove user A cannot retrieve user B's document or pass its chunk to the model; publish indexes only the current version; a new publish removes old-source eligibility; archive/void removes chunks and vector points; revoking access takes effect on the next query; retries are idempotent.

- [ ] **Step 3: Verify degraded and parsing paths**

Prove Qdrant-down returns keyword-only results; chat-down returns sources with answer unavailable; empty/no-evidence refuses; PDF/DOCX/TXT locators are preserved; unsupported, malformed, scanned/no-text, oversized files fail indexing without breaking other documents.

- [ ] **Step 4: Run required verification**

Run from backend:
    mvn test

Run from frontend:
    npm run type-check
    npm run build

For the opt-in API test, start the documented local MySQL/Redis/MinIO/Qdrant services, set TWD_LOCAL_ENV=true, then run mvn -Dtest=SearchApiTest test. Expected: all unit/build checks pass; the API test uses only local demo data and fake model endpoints. The empty-visible-scope SQL path returns an empty result without generating invalid IN () SQL.

- [ ] **Step 5: Review final scope and working tree**

Confirm no APIs target the online reference system, no excluded manufacturing/approval-platform tables are used, no unrelated user changes were reverted, and all new deployment/migration steps are documented.


## 执行记录（2026-12-16）

已落地两张派生表、迁移/菜单/配置、文本提取/分片、MySQL 与 Qdrant 客户端、持久任务与业务生命周期接入、权限过滤/复核、结构化引用问答、确认启用接口和双栏页面。队列采用每文档收敛任务与 revision/claim_token，代替两个方向任务，确保任务执行期间的新发布事件不会丢失。关键词先保存，向量不可用时仍可检索；同文档外部写入由 MySQL 会话锁串行化。

已验证：后端单测与 MockMvc、隔离 MySQL 迁移/关键词/并发、前端构建、本地浏览器假接口状态与导航。真实云端模型与运行实例联调待部署参数、迁移和管理员确认，不标记完整部署验收通过。

最终验证：75 项后端测试执行通过（其他 119 项按既有环境条件跳过）；前端类型检查/构建通过；本地浏览器覆盖查询所有主要状态和启用确认；git diff --check 通过。原进度表 116 行数据完整保留，追加两行待联调。独立 MySQL 测试实例与测试浏览器均已关闭。
