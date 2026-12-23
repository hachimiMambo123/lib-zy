package com.twd.doccenter.module.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.twd.doccenter.config.properties.SecurityProperties;
import com.twd.doccenter.module.search.controller.*;
import com.twd.doccenter.module.search.service.*;
import com.twd.doccenter.module.search.vo.SearchQueryResultVo;
import com.twd.doccenter.security.*;
import org.junit.jupiter.api.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SearchApiTest {
    MockMvc mvc;LoginUser user;
    DocumentSearchService search;SearchActivationService activation;
    @BeforeEach void setup() {
        search=mock(DocumentSearchService.class);activation=mock(SearchActivationService.class);
        var tokens=mock(JwtTokenProvider.class);var sessions=mock(LoginSessionStore.class);
        var resolver=mock(BearerTokenResolver.class);var properties=new SecurityProperties();properties.setPermitUrls(List.of());
        when(resolver.resolve(any())).thenReturn("test");
        when(tokens.parse("test")).thenReturn(new JwtTokenProvider.ParsedToken("session",1L,"test",java.time.Instant.now().plusSeconds(3600)));
        user=new LoginUser();user.setUserId(1L);when(sessions.get("session")).thenAnswer(i -> user);
        var interceptor=new JwtAuthInterceptor(tokens,sessions,resolver,properties,new ObjectMapper());
        mvc=MockMvcBuilders.standaloneSetup(new DocumentSearchController(search,activation,
                mock(com.twd.doccenter.module.search.business.BusinessQueryService.class)))
                .setControllerAdvice(new SearchExceptionHandler()).addInterceptors(interceptor).build();
    }
    @Test void permissionIsEnforcedBeforeReadingTextOrCallingModels() throws Exception {
        mvc.perform(post("/api/doc/search/query").contentType("application/json").content("{\"question\":\"问题\"}")).andExpect(status().isForbidden());
        mvc.perform(put("/api/doc/search/activation").contentType("application/json").content("{\"enabled\":true,\"cloudTransferConfirmed\":true}")).andExpect(status().isForbidden());
        verifyNoInteractions(search,activation);
    }
    @Test void validatesQuestionAndReturnsStandardEnvelope() throws Exception {
        user.setPermissions(Set.of("doc:document:smartSearch"));
        mvc.perform(post("/api/doc/search/query").contentType("application/json").content("{\"question\":\" \"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/doc/search/query").contentType("application/json").content("{\"question\":\""+"中".repeat(1001)+"\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(search);
        when(search.query(eq("问题"),any())).thenReturn(new SearchQueryResultVo("",false,"KEYWORD","无依据",List.of()));
        mvc.perform(post("/api/doc/search/query").contentType("application/json").content("{\"question\":\"问题\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.code").value(200)).andExpect(jsonPath("$.data.sources").isEmpty());
    }
}
