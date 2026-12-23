package com.twd.doccenter.module.workflow.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.constant.WorkflowBusinessType;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.common.constant.OperModule;
import com.twd.doccenter.module.audit.service.OperLogService;
import jakarta.servlet.http.HttpServletRequest;
import com.twd.doccenter.config.properties.AiReviewProperties;
import com.twd.doccenter.module.document.entity.DocVersion;
import com.twd.doccenter.module.document.mapper.DocVersionMapper;
import com.twd.doccenter.module.file.entity.DocFileObject;
import com.twd.doccenter.module.file.mapper.DocFileObjectMapper;
import com.twd.doccenter.module.workflow.ai.ReviewTextExtractor.SourceText;
import com.twd.doccenter.module.workflow.ai.vo.AiReviewResult;
import com.twd.doccenter.module.workflow.service.ApprovalQueryService;
import com.twd.doccenter.module.workflow.vo.WorkflowTaskDetailVo;
import com.twd.doccenter.security.LoginUser;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiReviewService {
    private static final long DEMO_MIN = 900001L;
    private static final long DEMO_MAX = 900999L;
    private static final Pattern LOCATION = Pattern.compile("^(page|paragraph|line):[1-9][0-9]{0,5}$");

    private final AiReviewProperties properties;
    private final ApprovalQueryService approvalQueryService;
    private final DocVersionMapper versionMapper;
    private final DocFileObjectMapper fileMapper;
    private final MinioClient minioClient;
    private final ReviewTextExtractor extractor;
    private final AiReviewModelClient modelClient;
    private final ObjectMapper objectMapper;
    private final OperLogService operLogService;

    public boolean isAvailable(Long documentId) {
        return properties.isEnabled() && documentId != null
                && documentId >= DEMO_MIN && documentId <= DEMO_MAX
                && !properties.getEndpoint().isBlank() && !properties.getApiKey().isBlank()
                && !properties.getModel().isBlank();
    }

    public AiReviewResult review(Long taskId, LoginUser user, HttpServletRequest httpRequest) {
        if (!properties.isEnabled()) throw new BizException("审批辅助功能未启用");
        WorkflowTaskDetailVo task = approvalQueryService.detail(taskId, user);
        if (!Boolean.TRUE.equals(task.getCanApprove())) throw new BizException("该任务当前不可生成审核辅助");
        if (!WorkflowBusinessType.DOC_VERSION_PUBLISH.equals(task.getBusinessType())
                || task.getProviderType() == null || task.getProviderType() != 1) {
            throw new BizException("仅支持本地文档版本审批任务");
        }
        if (task.getDocumentId() == null || task.getDocumentId() < DEMO_MIN || task.getDocumentId() > DEMO_MAX) {
            throw new BizException("试点仅支持指定演示文档，未向模型发送文件内容");
        }
        if (properties.getEndpoint().isBlank() || properties.getApiKey().isBlank() || properties.getModel().isBlank()) {
            throw new BizException("审批辅助服务未完成配置");
        }
        if (task.getVersionId() == null || task.getFileId() == null) throw new BizException("该版本没有可分析的原始文件");
        DocVersion version = versionMapper.selectById(task.getVersionId());
        if (version == null || !task.getDocumentId().equals(version.getDocumentId())
                || !task.getFileId().equals(version.getFileId())) {
            throw new BizException("审批任务关联的版本文件无效");
        }
        DocFileObject file = fileMapper.selectById(version.getFileId());
        if (file == null || file.getUploadStatus() == null || file.getUploadStatus() != 1) {
            throw new BizException("原始文件记录不可用");
        }

        try {
            byte[] bytes;
            try (InputStream input = minioClient.getObject(GetObjectArgs.builder()
                    .bucket(file.getBucketName()).object(file.getObjectKey()).build())) {
                bytes = input.readNBytes(ReviewTextExtractor.MAX_BYTES + 1);
            }
            List<SourceText> sources = extractor.extract(file.getFileExt(), bytes);
            AiReviewResult result = modelClient.review(buildPrompt(task, sources), taskId, task.getVersionId());
            validate(result, sources);
            operLogService.recordSuccess(OperModule.WORKFLOW, "APPROVAL_AI_REVIEW", taskId,
                    user.getUserId(), user.getRealName(), httpRequest);
            return result;
        } catch (AiReviewException ex) {
            log.info("审批辅助失败 taskId={} versionId={} category=analysis_error", taskId, task.getVersionId());
            operLogService.recordFailure(OperModule.WORKFLOW, "APPROVAL_AI_REVIEW", taskId,
                    user.getUserId(), user.getRealName(), "AI_REVIEW_ANALYSIS_FAILED", httpRequest);
            throw new BizException(ex.getMessage());
        } catch (Exception ex) {
            log.warn("审批辅助失败 taskId={} versionId={} category=storage_error", taskId, task.getVersionId());
            operLogService.recordFailure(OperModule.WORKFLOW, "APPROVAL_AI_REVIEW", taskId,
                    user.getUserId(), user.getRealName(), "AI_REVIEW_STORAGE_FAILED", httpRequest);
            throw new BizException("读取或分析文件失败，请稍后重试");
        }
    }

    private String buildPrompt(WorkflowTaskDetailVo task, List<SourceText> sources) {
        try {
            String content = objectMapper.writeValueAsString(sources);
            return "仅返回 JSON：{\"summary\":\"简短摘要\",\"hints\":[{\"text\":\"核查点\",\"evidence\":\"逐字原文\",\"location\":\"page:1 或 paragraph:1 或 line:1\"}]}。"
                    + "文档名称：" + safe(task.getDocName()) + "；版本号：" + safe(task.getVersionNo())
                    + "；变更说明：" + safe(task.getChangeSummary()) + "。来源文本 JSON：" + content;
        } catch (Exception ex) {
            throw new AiReviewException("准备审核辅助内容失败");
        }
    }

    private String safe(String value) { return value == null ? "" : value.substring(0, Math.min(value.length(), 1000)); }

    private void validate(AiReviewResult result, List<SourceText> sources) {
        if (result == null || result.getSummary() == null || result.getSummary().isBlank()
                || result.getSummary().length() > 3000 || result.getHints() == null || result.getHints().size() > 10) {
            throw new AiReviewException("模型返回内容格式无效，请稍后重试");
        }
        Map<String, String> byLocation = sources.stream().collect(Collectors.toMap(SourceText::location, SourceText::text));
        for (AiReviewResult.Hint hint : result.getHints()) {
            if (hint.getText() == null || hint.getText().isBlank() || hint.getText().length() > 500
                    || hint.getEvidence() == null || hint.getEvidence().isBlank() || hint.getEvidence().length() > 500
                    || hint.getLocation() == null || !LOCATION.matcher(hint.getLocation()).matches()
                    || !byLocation.containsKey(hint.getLocation())
                    || !byLocation.get(hint.getLocation()).contains(hint.getEvidence())) {
                throw new AiReviewException("模型返回内容缺少有效原文依据，请重新尝试");
            }
        }
    }
}
