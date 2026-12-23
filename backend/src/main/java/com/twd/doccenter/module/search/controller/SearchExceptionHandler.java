package com.twd.doccenter.module.search.controller;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.exception.BizException;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;

/** 搜索错误不记录异常对象，防止反序列化错误或 SQL 异常带出完整问题。 */
@Order(-10)
@RestControllerAdvice(assignableTypes=DocumentSearchController.class)
public class SearchExceptionHandler {
    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> business(BizException ex) {
        return ResponseEntity.status(ex.getCode()).body(ApiResponse.error(ex.getCode(),ex.getMessage()));
    }
    @ExceptionHandler({MethodArgumentNotValidException.class,HttpMessageNotReadableException.class})
    public ResponseEntity<ApiResponse<Void>> invalid(Exception ex) {
        return ResponseEntity.badRequest().body(ApiResponse.error(400,"请求格式不正确，问题须为 1 至 1000 个字符，启用状态不能为空"));
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> unavailable(Exception ex) {
        return ResponseEntity.internalServerError().body(ApiResponse.error(500,"智能检索服务暂不可用，请稍后重试"));
    }
}
