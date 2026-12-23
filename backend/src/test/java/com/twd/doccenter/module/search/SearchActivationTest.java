package com.twd.doccenter.module.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.common.exception.BizException;
import com.twd.doccenter.config.properties.AiSearchProperties;
import com.twd.doccenter.module.audit.service.OperLogService;
import com.twd.doccenter.module.search.ai.*;
import com.twd.doccenter.module.search.service.*;
import com.twd.doccenter.module.system.dto.ConfigSaveRequest;
import com.twd.doccenter.module.system.entity.SysConfig;
import com.twd.doccenter.module.system.mapper.SysConfigMapper;
import com.twd.doccenter.module.system.service.ConfigService;
import com.twd.doccenter.security.LoginUser;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SearchActivationTest {
    @Test void confirmationAndConfigurationRequiredBeforeActivation() {
        var props=new AiSearchProperties();var config=mock(ConfigService.class);var qdrant=mock(QdrantClient.class);
        var activation=new SearchActivationService(props,config,qdrant);var user=new LoginUser();
        assertThatThrownBy(() -> activation.activate(true,false,user,null)).isInstanceOf(BizException.class);
        props.setEnabled(true);
        assertThatThrownBy(() -> activation.activate(true,true,user,null)).isInstanceOf(BizException.class);
        verifyNoInteractions(qdrant,config);
        props.setEmbeddingEndpoint("https://example.test/embeddings");props.setEmbeddingApiKey("test");props.setEmbeddingModel("emb");
        props.setAnswerEndpoint("https://example.test/chat/completions");props.setAnswerApiKey("test");props.setAnswerModel("chat");
        doThrow(new SearchProviderException("dimensions")).when(qdrant).ensureCollection();
        assertThatThrownBy(() -> activation.activate(true,true,user,null)).isInstanceOf(BizException.class);
        verify(config,never()).updateSearchEnabled(anyBoolean(),any(),any());
        activation.activate(false,false,user,null);
        verify(config).updateSearchEnabled(false,user,null);
    }
    @Test void genericConfigCannotBypassConfirmationOrRenameOrDeleteProtectedKey() {
        var mapper=mock(SysConfigMapper.class);var logs=mock(OperLogService.class);
        var service=new ConfigService(mapper,new ObjectMapper(),logs);
        var row=new SysConfig();row.setId(9L);row.setConfigKey("ai.search.enabled");when(mapper.selectById(9L)).thenReturn(row);
        var request=new ConfigSaveRequest();request.setConfigKey("AI.SEARCH.ENABLED");
        assertThatThrownBy(() -> service.create(request,new LoginUser(),null)).isInstanceOf(BizException.class);
        request.setConfigKey("ordinary.key");
        assertThatThrownBy(() -> service.update(9L,request,new LoginUser(),null)).isInstanceOf(BizException.class);
        assertThatThrownBy(() -> service.delete(9L,new LoginUser(),null)).isInstanceOf(BizException.class);
        verify(mapper,never()).deleteById(9L);verifyNoInteractions(logs);
    }
}
