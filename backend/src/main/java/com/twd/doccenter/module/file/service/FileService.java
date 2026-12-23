package com.twd.doccenter.module.file.service;

import com.twd.doccenter.common.api.ResultCode;
import com.twd.doccenter.common.constant.DocAccessType;
import com.twd.doccenter.common.constant.FileObjectStatus;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.module.audit.service.DocAccessLogService;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.document.entity.DocDocument;
import com.twd.doccenter.module.document.service.DocumentService;
import com.twd.doccenter.module.document.vo.DocumentAccessVo;
import com.twd.doccenter.module.file.dto.FileQuery;
import com.twd.doccenter.module.file.entity.DocFileObject;
import com.twd.doccenter.module.file.mapper.DocFileObjectMapper;
import com.twd.doccenter.module.file.vo.DocFileVo;
import com.twd.doccenter.module.file.vo.FileObjectVo;
import com.twd.doccenter.module.file.vo.FileUrlVo;
import com.twd.doccenter.module.file.vo.UploadPolicyVo;
import com.twd.doccenter.module.system.service.ConfigService;
import com.twd.doccenter.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.unit.DataSize;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * 文件服务（需求 M09-001 ~ M09-004）。
 *
 * <p>四件事：通用上传、按文件编号/文档/版本查文件、预览与下载链接、在线预览可用性判定。
 * 几条固定口径：
 * <ul>
 *   <li><b>文件对象即存储里真实存在的对象</b>：上传失败不留 {@code doc_file_object} 行，
 *       只在操作日志与服务器日志里留痕，避免出现指向空对象的记录；</li>
 *   <li><b>对象键含 UUID</b>（{@code doc/yyyyMM/<uuid>.<后缀>}）：同名文件反复上传也不会互相覆盖
 *       ；</li>
 *   <li><b>大小上限与后缀白名单读 {@code sys_config}</b>：上限取
 *       {@code doc.maxUploadSizeMb} 与 Spring 兜底值中的较小者（Spring 的
 *       {@code max-file-size} 会先拦住更大的请求，取小值才不会给出与事实不符的提示）；</li>
 *   <li><b>能不能下载由两层把关</b>：下载 {@code doc:document:download}、预览
 *       {@code doc:document:preview}、查看 {@code doc:document:view}、上传任一上传类标识，
 *       这是权限标识层；文件挂在文档版本上时再叠一层文档级判定——可见性（部门数据范围 +
 *       访问策略 + 权限规则）与该文档上的预览 / 下载动作，两层都过才发链接。
 *       文档级判定复用模块六的 {@code DocumentService}，不在这里另写一套规则。
 *       文件还没回填到版本时（通用上传后的中间态）只允许上传人自己取、超管放行，
 *       避免拿 fileId 枚举到别人尚未归档的临时文件。</li>
 * </ul>
 *
 * <p>上传到对象存储与写库不是同一个事务，顺序固定为"先传对象、再写库、失败补偿删对象"：
 * 反过来（先写库）在传输失败时会留下指向空对象的记录，前端点预览才发现文件不存在。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileService {

    /** 单文件最大上传大小（MB）的配置键 */
    private static final String CONFIG_MAX_UPLOAD_SIZE_MB = "doc.maxUploadSizeMb";

    /** 允许上传的文件后缀配置键 */
    private static final String CONFIG_ALLOWED_FILE_EXT = "doc.allowedFileExt";

    /** 操作日志的业务类型 */
    private static final String BIZ_UPLOAD = "FILE_UPLOAD";

    /** 存储类型：1 MinIO */
    private static final int STORAGE_TYPE_MINIO = 1;

    /** {@code doc_file_object.original_file_name} 列宽 */
    private static final int MAX_ORIGINAL_FILE_NAME_LENGTH = 255;

    /** {@code doc_file_object.file_ext} 列宽 */
    private static final int MAX_FILE_EXT_LENGTH = 32;

    /** 对象键的目录前缀与按月份分目录的格式 */
    private static final String OBJECT_KEY_PREFIX = "doc";
    private static final DateTimeFormatter OBJECT_KEY_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    /** 版本内文件角色：原始文件 / 预览件（与 XML 里的取值一致） */
    private static final String FILE_ROLE_MAIN = "MAIN";
    private static final String FILE_ROLE_PREVIEW = "PREVIEW";

    /** 默认的 MIME 类型，浏览器没给或给空时使用 */
    private static final String DEFAULT_CONTENT_TYPE = "application/octet-stream";

    /**
     * 可以在浏览器里直接打开的格式：PDF、常见图片与纯文本。
     * Office 与 CAD 文件不能内嵌预览（浏览器渲染不了），前端引导用户下载后查看。
     */
    private static final Set<String> PREVIEWABLE_EXT = Set.of(
            "pdf", "jpg", "jpeg", "png", "gif", "bmp", "webp", "txt", "csv", "log", "md");

    private final DocFileObjectMapper docFileObjectMapper;
    private final MinioStorage minioStorage;
    private final ConfigService configService;
    private final OperLogService operLogService;
    private final DocAccessLogService docAccessLogService;
    private final DocumentService documentService;
    private final OfficePreviewService officePreviewService;

    /**
     * Spring 侧的上传兜底上限（{@code spring.servlet.multipart.max-file-size}）。
     * 超过它的请求在进入业务代码之前就会被拒，因此业务提示里的上限不能大于它。
     */
    @Value("${spring.servlet.multipart.max-file-size:200MB}")
    private DataSize springMaxUploadSize;

    /** 上传约束：前端上传组件用它设置 accept 与大小提示 */
    public UploadPolicyVo uploadPolicy() {
        UploadPolicyVo vo = new UploadPolicyVo();
        vo.setMaxUploadSizeMb(effectiveMaxUploadSizeMb());
        vo.setAllowedFileExt(requireAllowedFileExt());
        return vo;
    }

    /**
     * 通用文件上传（需求 M09-001）：落对象存储 + 记 {@code doc_file_object}，
     * 返回原始文件名、大小、类型与摘要（MD5 / SHA256）。
     *
     * <p>只负责"存下来并如实登记"，不建立与文档版本的关联——回填
     * {@code doc_version.file_id} / {@code preview_file_id} 与
     * {@code file_upload_status} 由上传版本的模块五在做完文档与版本校验后完成。
     */
    @Transactional
    public FileObjectVo upload(MultipartFile file, LoginUser operator, HttpServletRequest request) {
        if (file == null) {
            throw new BizException("请选择要上传的文件");
        }
        Path tempFile = null;
        String objectKey = null;
        try {
            if (file.getSize() <= 0) {
                throw new BizException("上传的文件为空，请重新选择文件");
            }
            String originalFileName = resolveOriginalFileName(file.getOriginalFilename());
            String fileExt = resolveFileExt(originalFileName);
            List<String> allowedFileExt = requireAllowedFileExt();
            if (!allowedFileExt.contains(fileExt)) {
                throw new BizException("不支持的文件类型：" + fileExt
                        + "，允许上传的类型：" + String.join("、", allowedFileExt));
            }
            long maxUploadSizeMb = effectiveMaxUploadSizeMb();
            if (file.getSize() > maxUploadSizeMb * 1024 * 1024) {
                throw new BizException("文件大小不能超过 " + maxUploadSizeMb + " MB");
            }
            String contentType = resolveContentType(file.getContentType());

            String uuid = UUID.randomUUID().toString().replace("-", "");
            String storedFileName = uuid + "." + fileExt;
            objectKey = OBJECT_KEY_PREFIX + "/" + LocalDate.now().format(OBJECT_KEY_MONTH) + "/" + storedFileName;

            tempFile = Files.createTempFile("twd-upload-", ".tmp");
            Digest digest = copyAndDigest(file, tempFile);

            minioStorage.put(objectKey, tempFile, digest.size(), contentType);

            DocFileObject fileObject = new DocFileObject();
            fileObject.setBucketName(minioStorage.bucketName());
            fileObject.setObjectKey(objectKey);
            fileObject.setOriginalFileName(originalFileName);
            fileObject.setStoredFileName(storedFileName);
            fileObject.setFileExt(fileExt);
            fileObject.setContentType(contentType);
            fileObject.setFileSize(digest.size());
            fileObject.setFileMd5(digest.md5());
            fileObject.setFileSha256(digest.sha256());
            fileObject.setUploadStatus(FileObjectStatus.SUCCESS);
            fileObject.setStorageType(STORAGE_TYPE_MINIO);
            fileObject.setCreatedBy(operator.getUserId());
            docFileObjectMapper.insert(fileObject);

            operLogService.recordSuccess(OperModule.FILE, BIZ_UPLOAD, fileObject.getId(),
                    operator.getUserId(), operator.getRealName(), request);
            log.info("文件上传成功 fileId={} ext={} size={} 操作人={}",
                    fileObject.getId(), fileExt, digest.size(), operator.getUsername());

            // created_at 由数据库默认值生成，回查一次才能把真实入库时间返回给前端
            return toVo(docFileObjectMapper.selectById(fileObject.getId()));
        } catch (BizException ex) {
            // 校验不通过或对象存储失败：文案已经是给用户看的，补一条失败留痕后原样抛出
            operLogService.recordFailure(OperModule.FILE, BIZ_UPLOAD, null,
                    operator.getUserId(), operator.getRealName(), ex.getMessage(), request);
            throw ex;
        } catch (Exception ex) {
            // 未预期异常（如写库失败）：把已经传上去的对象补删掉，避免留下没有记录的文件；
            // 审计日志只写通用文案，底层异常细节进服务器日志，不给管理员看 SQL 报错
            if (objectKey != null) {
                minioStorage.removeQuietly(objectKey);
            }
            log.error("文件上传失败 objectKey={} 原因={}", objectKey, ex.getMessage(), ex);
            operLogService.recordFailure(OperModule.FILE, BIZ_UPLOAD, null,
                    operator.getUserId(), operator.getRealName(), "文件上传失败", request);
            throw new BizException("文件上传失败，请稍后重试");
        } finally {
            deleteQuietly(tempFile);
        }
    }

    /** 文件详情：按文件编号查（需求 M09-002） */
    public FileObjectVo detail(Long fileId, LoginUser user) {
        DocFileObject file = requireFile(fileId);
        requireFileAccess(file, docFileObjectMapper.selectFileOwner(fileId), user,
                DocumentAccessVo::getCanView, "无权查看该文件");
        return toVo(file);
    }

    /**
     * 按文档或版本查文件（需求 M09-002）。
     *
     * <p>文档与版本条件都给时按交集处理；一个都不给直接报参数错误——
     * 否则等于把整库的版本文件查出来。
     *
     * <p>只给版本时先按版本反查文档编号再判权限：否则换个版本编号就能绕过文档可见性。
     */
    public List<DocFileVo> queryFiles(FileQuery query, LoginUser user) {
        if (query.getDocumentId() == null && query.getVersionId() == null) {
            throw new BizException("请指定文档或版本");
        }
        if (query.getDocumentId() != null) {
            documentService.requireVisibleDocument(query.getDocumentId(), user);
        } else {
            Long documentId = docFileObjectMapper.selectDocumentIdByVersionId(query.getVersionId());
            if (documentId != null) {
                documentService.requireVisibleDocument(documentId, user);
            }
        }
        List<DocFileVo> files = docFileObjectMapper.selectVersionFiles(query.getDocumentId(), query.getVersionId());
        files.forEach(file -> file.setPreviewable(isPreviewSupported(file.getFileExt())));
        return files;
    }

    /**
     * 预览链接（需求 M09-003、M09-004）：浏览器可直接渲染的格式直接发链接；
     * Office 格式先检查权限，再转换为 PDF；其余类型明确拒绝并引导下载。
     *
     * <p>文件挂在文档版本上时写一条访问日志（{@code access_type = 2 在线预览}）。
     */
    public FileUrlVo previewUrl(Long fileId, LoginUser operator, HttpServletRequest request) {
        DocFileObject file = requireFile(fileId);
        DocFileVo owner = docFileObjectMapper.selectFileOwner(fileId);
        // 先判权限再判格式：不支持的格式不该成为"这个文件存在且我能看到"的信号
        requireFileAccess(file, owner, operator, DocumentAccessVo::getCanPreview, "没有预览该文档的权限");
        if (isOfficeDocument(file.getFileExt())) {
            if (owner == null || owner.getVersionId() == null) {
                throw unsupportedPreview(file);
            }
            DocFileObject preview = officePreviewService.previewFile(file, owner.getVersionId(), operator);
            recordAccess(owner, DocAccessType.PREVIEW, operator, request);
            return buildUrl(preview, false);
        }
        if (!isPreviewable(file.getFileExt())) {
            throw unsupportedPreview(file);
        }
        recordAccess(owner, DocAccessType.PREVIEW, operator, request);
        return buildUrl(file, false);
    }

    /**
     * 下载链接（需求 M09-003、M09-004）：返回带原始文件名的预签名地址，浏览器直接存盘。
     *
     * <p>访问日志按"下载的是哪一份"记：原始文件记 {@code 3 下载原件}，
     * 预览件记 {@code 4 下载受控件}；还没关联到文档的文件不写访问日志。
     * 是否允许下载由权限标识与文档级权限规则（模块六）共同决定。
     */
    public FileUrlVo downloadUrl(Long fileId, LoginUser operator, HttpServletRequest request) {
        DocFileObject file = requireFile(fileId);
        DocFileVo owner = docFileObjectMapper.selectFileOwner(fileId);
        requireFileAccess(file, owner, operator, DocumentAccessVo::getCanDownload, "没有下载该文档的权限");
        int accessType = (owner != null && FILE_ROLE_PREVIEW.equals(owner.getFileRole()))
                ? DocAccessType.DOWNLOAD_CONTROLLED
                : DocAccessType.DOWNLOAD_ORIGINAL;
        recordAccess(owner, accessType, operator, request);
        return buildUrl(file, true);
    }

    /**
     * 文件能不能读（预览 / 下载 / 查详情）的两层判定。
     *
     * <p>第一层是接口上的权限标识（控制器注解），第二层是这里：
     * <ul>
     *   <li>文件挂在文档版本上：取所属文档，判可见性（部门数据范围 + 访问策略 + 权限规则）与该文档上的动作；</li>
     *   <li>文件还没回填到任何版本（通用上传后的中间态）：没有文档可判，**只允许上传人自己取，超管放行**。
     *       否则有 {@code doc:document:view} 的账号拿 fileId 逐个试，就能读到别人刚上传、尚未归档的临时文件。</li>
     * </ul>
     */
    private void requireFileAccess(DocFileObject file, DocFileVo owner, LoginUser user,
                                   Function<DocumentAccessVo, Boolean> action, String message) {
        if (owner == null || owner.getDocumentId() == null) {
            if (!user.isAdmin() && !Objects.equals(file.getCreatedBy(), user.getUserId())) {
                throw new BizException(ResultCode.FORBIDDEN, "该文件尚未关联到文档，只有上传人可以访问");
            }
            log.debug("文件尚未关联到文档版本，按上传人判定 fileId={} 上传人={}", file.getId(), file.getCreatedBy());
            return;
        }
        DocDocument document = documentService.requireVisibleDocument(owner.getDocumentId(), user);
        documentService.requireAction(document, user, action, message);
    }

    /** 数据源里查文件对象，查不到按 404 语义返回 */
    private DocFileObject requireFile(Long fileId) {
        DocFileObject file = docFileObjectMapper.selectById(fileId);
        if (file == null) {
            throw new BizException(ResultCode.NOT_FOUND, "文件不存在");
        }
        return file;
    }

    private FileUrlVo buildUrl(DocFileObject file, boolean attachment) {
        FileUrlVo vo = new FileUrlVo();
        vo.setFileId(file.getId());
        vo.setOriginalFileName(file.getOriginalFileName());
        vo.setFileSize(file.getFileSize());
        vo.setContentType(file.getContentType());
        vo.setPreviewable(isPreviewSupported(file.getFileExt()));
        vo.setUrl(minioStorage.presignedGetUrl(file.getObjectKey(), file.getOriginalFileName(),
                file.getContentType(), attachment));
        vo.setExpiresAt(LocalDateTime.now().plusMinutes(minioStorage.presignExpireMinutes()));
        return vo;
    }

    /** 文件挂在文档版本上时写访问日志；通用上传后还没关联到版本的文件不写 */
    private void recordAccess(DocFileVo owner, int accessType, LoginUser operator, HttpServletRequest request) {
        if (owner == null) {
            log.debug("文件未关联到文档版本，跳过访问日志 accessType={}", accessType);
            return;
        }
        docAccessLogService.recordSuccess(owner.getDocumentId(), owner.getVersionId(), accessType, operator, request);
    }

    /**
     * 后缀是否能由浏览器直接渲染（PDF / 图片 / 纯文本）。开放接口复用该判定，
     * 因为开放接口只签发源对象 URL，不触发需登录权限的 Office 转换。
     */
    public boolean isPreviewable(String fileExt) {
        return fileExt != null && (PREVIEWABLE_EXT.contains(fileExt.toLowerCase(Locale.ROOT))
                || isOfficeDocument(fileExt));
    }

    /** 后缀是否能由浏览器直接渲染；开放接口只签源对象 URL，不执行 Office 转换。 */
    public boolean isDirectlyPreviewable(String fileExt) {
        return fileExt != null && PREVIEWABLE_EXT.contains(fileExt.toLowerCase(Locale.ROOT));
    }

    private boolean isPreviewSupported(String fileExt) {
        return isPreviewable(fileExt) || isOfficeDocument(fileExt);
    }

    private boolean isOfficeDocument(String fileExt) {
        return fileExt != null && Set.of("doc", "docm", "docx", "xls", "xlsx", "ppt", "pptx")
                .contains(fileExt.toLowerCase(Locale.ROOT));
    }

    private BizException unsupportedPreview(DocFileObject file) {
        return new BizException("该文件类型（" + file.getFileExt() + "）不支持在线预览，请下载后查看");
    }

    /**
     * 生效的单文件大小上限（MB）：取配置值与 Spring 兜底值中较小的一个。
     *
     * <p>配置缺失、停用或不是正整数时退回 Spring 兜底值，上传仍然可用，
     * 不会因为少了一条配置就让全系统传不了文件。
     */
    private long effectiveMaxUploadSizeMb() {
        long springMaxMb = springMaxUploadSize.toMegabytes();
        return configService.findEnabledValue(CONFIG_MAX_UPLOAD_SIZE_MB)
                .map(this::parseSizeMb)
                .filter(mb -> mb > 0)
                .map(mb -> Math.min(mb, springMaxMb))
                .orElse(springMaxMb);
    }

    private long parseSizeMb(String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            log.warn("配置 {} 不是合法数字，已退回 Spring 兜底上限：值={}", CONFIG_MAX_UPLOAD_SIZE_MB, value);
            return -1L;
        }
    }

    /**
     * 允许上传的后缀白名单。没配置或已停用时<b>拒绝上传</b>而不是放开：
     * 白名单是限制类参数，读不到时按"允许一切"处理等于悄悄取消了限制。
     */
    private List<String> requireAllowedFileExt() {
        List<String> allowed = configService.findEnabledValue(CONFIG_ALLOWED_FILE_EXT)
                .map(this::parseFileExtList)
                .orElse(List.of());
        if (allowed.isEmpty()) {
            throw new BizException("系统未配置允许上传的文件类型（" + CONFIG_ALLOWED_FILE_EXT + "），请联系管理员");
        }
        return allowed;
    }

    private List<String> parseFileExtList(String value) {
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .map(ext -> ext.toLowerCase(Locale.ROOT))
                .map(ext -> ext.startsWith(".") ? ext.substring(1) : ext)
                .filter(ext -> !ext.isEmpty())
                .distinct()
                .toList();
    }

    /** 原始文件名：去掉客户端可能带上的路径前缀，长度超过列宽直接拒绝（不静默截断） */
    private String resolveOriginalFileName(String rawFileName) {
        if (rawFileName == null || rawFileName.isBlank()) {
            throw new BizException("无法获取上传文件名，请重新选择文件");
        }
        String fileName = rawFileName.trim().replace('\\', '/');
        int slashIndex = fileName.lastIndexOf('/');
        if (slashIndex >= 0) {
            fileName = fileName.substring(slashIndex + 1);
        }
        if (fileName.isBlank()) {
            throw new BizException("无法获取上传文件名，请重新选择文件");
        }
        if (fileName.length() > MAX_ORIGINAL_FILE_NAME_LENGTH) {
            throw new BizException("文件名过长（最多 " + MAX_ORIGINAL_FILE_NAME_LENGTH + " 个字符），请改名后重试");
        }
        return fileName;
    }

    private String resolveFileExt(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            throw new BizException("无法识别文件类型，请上传带扩展名的文件");
        }
        String fileExt = fileName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        if (fileExt.length() > MAX_FILE_EXT_LENGTH || !fileExt.matches("[a-z0-9]+")) {
            throw new BizException("文件扩展名不合法：" + fileExt);
        }
        return fileExt;
    }

    private String resolveContentType(String contentType) {
        return (contentType == null || contentType.isBlank()) ? DEFAULT_CONTENT_TYPE : contentType.trim();
    }

    /** 边落临时文件边算 MD5 与 SHA256，大文件不占内存 */
    private Digest copyAndDigest(MultipartFile file, Path target) throws IOException, NoSuchAlgorithmException {
        MessageDigest md5 = MessageDigest.getInstance("MD5");
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        long size = 0L;
        try (InputStream input = file.getInputStream();
             DigestInputStream md5Stream = new DigestInputStream(input, md5);
             DigestInputStream sha256Stream = new DigestInputStream(md5Stream, sha256);
             OutputStream output = Files.newOutputStream(target, StandardOpenOption.TRUNCATE_EXISTING)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = sha256Stream.read(buffer)) != -1) {
                output.write(buffer, 0, read);
                size += read;
            }
        }
        return new Digest(toHex(md5.digest()), toHex(sha256.digest()), size);
    }

    private String toHex(byte[] digest) {
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte value : digest) {
            hex.append(Character.forDigit((value >> 4) & 0xF, 16));
            hex.append(Character.forDigit(value & 0xF, 16));
        }
        return hex.toString();
    }

    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ex) {
            log.warn("临时文件清理失败 path={} 原因={}", path, ex.getMessage());
        }
    }

    private FileObjectVo toVo(DocFileObject fileObject) {
        FileObjectVo vo = new FileObjectVo();
        vo.setId(fileObject.getId());
        vo.setOriginalFileName(fileObject.getOriginalFileName());
        vo.setStoredFileName(fileObject.getStoredFileName());
        vo.setFileExt(fileObject.getFileExt());
        vo.setContentType(fileObject.getContentType());
        vo.setFileSize(fileObject.getFileSize());
        vo.setFileMd5(fileObject.getFileMd5());
        vo.setFileSha256(fileObject.getFileSha256());
        vo.setUploadStatus(fileObject.getUploadStatus());
        vo.setPreviewable(isPreviewSupported(fileObject.getFileExt()));
        vo.setCreatedAt(fileObject.getCreatedAt());
        return vo;
    }

    /** 一次流式读取得到的摘要与字节数 */
    private record Digest(String md5, String sha256, long size) {
    }
}
