package com.twd.doccenter.module.workflow.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.config.properties.AiReviewProperties;
import com.twd.doccenter.module.document.mapper.DocVersionMapper;
import com.twd.doccenter.module.file.mapper.DocFileObjectMapper;
import com.twd.doccenter.module.workflow.service.ApprovalQueryService;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.workflow.vo.WorkflowTaskDetailVo;
import com.twd.doccenter.security.LoginUser;
import io.minio.MinioClient;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class AiReviewServiceTest {
    @Test
    void rejectsTasksOutsideDemoRangeBeforeReadingAnyFile() {
        var properties = new AiReviewProperties();
        properties.setEnabled(true);
        properties.setEndpoint("http://localhost/chat/completions");
        properties.setApiKey("test");
        properties.setModel("test-model");
        var query = mock(ApprovalQueryService.class);
        var versions = mock(DocVersionMapper.class);
        var files = mock(DocFileObjectMapper.class);
        var model = mock(AiReviewModelClient.class);
        var detail = new WorkflowTaskDetailVo();
        detail.setCanApprove(true);
        detail.setBusinessType("DOC_VERSION_PUBLISH");
        detail.setProviderType(1);
        detail.setDocumentId(1001L);
        when(query.detail(eq(42L), any(LoginUser.class))).thenReturn(detail);
        var service = new AiReviewService(properties, query, versions, files, mock(MinioClient.class),
                new ReviewTextExtractor(), model, new ObjectMapper(), mock(OperLogService.class));

        assertThatThrownBy(() -> service.review(42L, new LoginUser(), null))
                .isInstanceOf(com.twd.doccenter.common.exception.BizException.class)
                .hasMessageContaining("演示文档");
        verifyNoInteractions(versions, files, model);
    }

    @Test
    void rejectsTasksWithoutReviewPermissionBeforeFileRead() {
        var properties = new AiReviewProperties();
        properties.setEnabled(true);
        var query = mock(ApprovalQueryService.class);
        var versions = mock(DocVersionMapper.class);
        var files = mock(DocFileObjectMapper.class);
        var detail = new WorkflowTaskDetailVo();
        detail.setCanApprove(false);
        when(query.detail(eq(42L), any(LoginUser.class))).thenReturn(detail);
        var service = new AiReviewService(properties, query, versions, files, mock(MinioClient.class),
                new ReviewTextExtractor(), mock(AiReviewModelClient.class), new ObjectMapper(), mock(OperLogService.class));

        assertThatThrownBy(() -> service.review(42L, new LoginUser(), null))
                .isInstanceOf(com.twd.doccenter.common.exception.BizException.class)
                .hasMessageContaining("不可生成");
        verifyNoInteractions(versions, files);
    }
}
