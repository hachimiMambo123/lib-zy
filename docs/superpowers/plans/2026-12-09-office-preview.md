# Office 文档在线预览 Implementation Plan

> **For agentic workers:** Execute the steps in this plan in order and track each checkbox as it completes.

**Goal:** 在文档版本预览入口支持 DOC、DOCM、DOCX、XLS、XLSX、PPT、PPTX 在线阅读，原文件下载不变，DWG/DXF 仍提示下载。

**Architecture:** 文件服务在现有权限校验后识别 Office 后缀，使用本机 LibreOffice headless 将原文件转为 PDF；转换结果存入 MinIO 并用版本 `preview_file_id` 缓存。预览响应对 PDF 预览件生成现有短时预签名 URL，前端继续使用现有 PDF iframe。

**Tech Stack:** Java 21 / Spring Boot / MyBatis-Plus / MinIO；Vue 3 / TypeScript；LibreOffice headless。

---

## 文件结构与职责

- Create `backend/src/main/java/com/twd/doccenter/config/properties/OfficePreviewProperties.java`：LibreOffice 路径、超时、输入/输出大小限制配置。
- Create `backend/src/main/java/com/twd/doccenter/module/file/service/OfficeDocumentConverter.java`：临时目录、受限子进程转换、PDF 产物校验与清理。
- Modify `backend/src/main/java/com/twd/doccenter/module/file/service/FileService.java`：Office 扩展判定；先校验当前用户文件/文档权限，再生成或复用 PDF 预览件，复用现有访问审计与 URL 生成。
- Modify `backend/src/main/java/com/twd/doccenter/module/file/service/MinioStorage.java`：增加只读对象下载到临时文件能力，沿用现有 MinIO 客户端封装。
- Modify `backend/src/main/java/com/twd/doccenter/module/document/mapper/DocVersionMapper.java`：增加带版本 ID 条件的预览件关联更新方法。
- Modify `backend/src/main/resources/mapper/document/DocVersionMapper.xml`：实现预览件关联更新。
- Modify `frontend/src/components/FilePreviewDialog.vue`：根据预览接口返回的文件名而非原始 DOCX 文件名选择 iframe 类型。
- Modify `backend/src/main/resources/application.yml`、`backend/src/main/resources/application-local.yml.example`：提供无敏感信息的转换配置默认值和本地覆盖示例。
- Modify `docs/部署说明.md`、`docs/接口说明.md`、`docs/待办清单.md`：记录转换器安装配置、预览口径和新范围裁定。
- Create `backend/src/test/java/com/twd/doccenter/module/file/service/OfficeDocumentConverterTest.java`：验证扩展名/输出校验、超时及无效转换结果。
- Extend `backend/src/test/java/com/twd/doccenter/module/file/FileApiTest.java`：断言 Office 后缀走预览路径、DWG/DXF 仍拒绝；需要 LibreOffice 的端到端断言仅在显式配置可用转换器时执行。

## Task 1: Converter configuration and process boundary

- [x] Add validated `OfficePreviewProperties` with defaults: executable `soffice`, timeout 60 seconds, input max 100 MiB, output max 200 MiB, temp root from `java.io.tmpdir`.
- [x] Register it through the existing configuration-properties scan and add matching YAML keys; confirm application startup still binds existing properties.
- [x] Implement converter with per-invocation random directory and LibreOffice `-env:UserInstallation=file://...` profile; pass only the random input path, use `--headless --nologo --nodefault --nolockcheck --convert-to pdf --outdir <dir> <input>`.
- [x] Start process without shell interpolation, wait with timeout, terminate forcibly on timeout, capture bounded diagnostic output, require exit code 0 and exactly the expected PDF.
- [x] Reject empty/oversized input before launch; validate output begins with `%PDF-`, is nonempty and under output cap; always recursively remove only the converter-created random temp directory.
- [x] Run targeted converter tests for missing converter and oversized input for success, nonzero exit, timeout, missing PDF, invalid header, oversized result; do not require system LibreOffice for unit tests.

## Task 2: Secure cache and object storage integration

- [x] Add MinIO download-to-path method using `GetObject` stream and bounded copy; convert storage failures to a generic business error without exposing object keys.
- [x] Add optimistic version preview association and legacy demo placeholder cleanup that updates only the matching version whose preview ID is null; verify exactly one affected row before treating it as the cache winner.
- [x] In `FileService.previewUrl`, keep `requireFileAccess` before any conversion or cached preview lookup; when the source is Office and attached to a version, load/validate cached PDF preview metadata, otherwise download and convert.
- [x] Persist the generated PDF to a UUID object key; insert a `doc_file_object` row with PDF MIME, computed size and digests, upload status success, createdBy current user; attach it atomically to the source version.
- [x] Coordinate concurrent conversions per version within the process; after a lost database race, discard this attempt's MinIO object and use the winning preview file. On DB failure, remove the new object and avoid leaving a file row or version association.
- [x] Keep preview access logging once per successful request against the original document/version; do not log failed conversion as a successful preview. Ensure generic unassociated Office uploads cannot trigger conversion.
- [ ] Service race/rollback integration tests remain pending; external converter is unavailable locally, cache hit, cache miss, race winner, rollback compensation, and access log behavior.

## Task 3: Frontend preview and documented behavior

- [x] Change dialog loading state to maintain source filename separately from returned preview filename; select PDF iframe from returned `originalFileName`, while keeping image/text selection intact.
- [x] Ensure a source Office file returning a `.pdf` preview opens as PDF even when the dialog title remains the original filename.
- [x] Update interface and pending-decision docs: supported Office set; LibreOffice dependency/configuration; CAD remains unsupported; no DB schema change; original download is preserved.
- [x] Update deployment instructions for Windows and Linux executable configuration, timeout/size knobs and behavior when converter is missing.
- [x] Run full `mvn test` and frontend `npm run build`; verify no regressions in existing PDF/image/text branches.

## Task 4: Local end-to-end verification

- [x] Check local LibreOffice availability: `soffice` is not installed on this machine, so live Office conversion cannot run here with configured executable; if missing, install/configure only through an approved local environment path or report the precise missing prerequisite without modifying online resources.
- [ ] Using local database and MinIO only, preview one DOCX, XLSX and PPTX version; verify first call creates a PDF preview file, second reuses it, output begins `%PDF-`, and `preview_file_id` points to that object.
- [ ] Verify DOC/DOCM/XLS/PPT use the same converter branch with representative valid files where available; verify downloads still return original extension/bytes.
- [ ] Verify DWG/DXF receive the existing clear unsupported-preview response and existing PDF/image/text preview still works.
- [ ] Verify access log contains one successful preview event per user action and an unauthorized user cannot start or retrieve a conversion.
- [ ] Review `git status` and diffs; ensure pre-existing approval-assist edits and untracked files remain untouched.
