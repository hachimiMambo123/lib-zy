package com.twd.doccenter.module.search.controller;
import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.module.search.dto.*;
import com.twd.doccenter.module.search.vo.*;
import com.twd.doccenter.module.search.service.*;
import com.twd.doccenter.module.search.business.BusinessQueryResultVo;
import com.twd.doccenter.module.search.business.BusinessQueryService;
import com.twd.doccenter.security.*;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/doc/search")
@RequiredArgsConstructor
public class DocumentSearchController {
    private final DocumentSearchService search;
    private final SearchActivationService activation;
    private final BusinessQueryService businessQuery;
    @PostMapping("/query")
    @RequiresPermission("doc:document:smartSearch")
    public ApiResponse<SearchQueryResultVo> query(@Valid @RequestBody SearchQueryRequest request) {
        return ApiResponse.success(search.query(request.question(),LoginUserContext.require()));
    }
    @PostMapping("/business-query")
    @RequiresPermission("doc:document:smartSearch")
    public ApiResponse<BusinessQueryResultVo> businessQuery(@Valid @RequestBody SearchQueryRequest request) {
        return ApiResponse.success(businessQuery.query(request.question(), LoginUserContext.require()));
    }
    @PutMapping("/activation")
    @RequiresPermission("system:config:edit")
    public ApiResponse<Void> activate(@Valid @RequestBody SearchActivationRequest request,HttpServletRequest http) {
        activation.activate(request.enabled(),request.cloudTransferConfirmed(),LoginUserContext.require(),http);
        return ApiResponse.success();
    }
}


