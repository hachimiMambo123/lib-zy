package com.twd.doccenter.common.exception;

import com.twd.doccenter.common.api.ApiResponse;
import com.twd.doccenter.common.api.ResultCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.Objects;

/**
 * 全局异常处理：把各类异常收敛成 {@code { code, message, data }}，不向前端暴露堆栈与底层细节。
 *
 * <p>HTTP 状态与响应体 code 保持一致（400/401/403/404/409/500），
 * 这样 curl、Nginx 日志、前端拦截器的判断口径统一，不用记两套规则。
 *
 * <p>记录口径：业务异常与参数问题按 WARN 记一行（属于预期内的失败），
 * 未预期异常按 ERROR 记完整堆栈便于排查。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：文案已经是可以直接给用户看的，原样返回 */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResponse<Void>> handleBizException(BizException ex, HttpServletRequest request) {
        log.warn("业务异常 uri={} code={} message={}", request.getRequestURI(), ex.getCode(), ex.getMessage());
        return error(ex.getCode(), ex.getMessage());
    }

    /** 请求体上的 DTO 校验失败（@RequestBody + @Valid），取第一条提示返回 */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public ResponseEntity<ApiResponse<Void>> handleBindException(Exception ex, HttpServletRequest request) {
        BindingResult bindingResult = ex instanceof MethodArgumentNotValidException methodArgumentNotValid
                ? methodArgumentNotValid.getBindingResult()
                : ((BindException) ex).getBindingResult();
        String message = bindingResult.getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(ResultCode.BAD_REQUEST.getMessage());
        log.warn("参数校验失败 uri={} message={}", request.getRequestURI(), message);
        return error(ResultCode.BAD_REQUEST, message);
    }

    /** 方法参数上的约束校验失败（@Validated + @RequestParam 等） */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException ex,
                                                                        HttpServletRequest request) {
        String message = ex.getConstraintViolations().stream()
                .map(violation -> violation.getMessage())
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(ResultCode.BAD_REQUEST.getMessage());
        log.warn("参数校验失败 uri={} message={}", request.getRequestURI(), message);
        return error(ResultCode.BAD_REQUEST, message);
    }

    /** 缺少必填查询参数 */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameter(MissingServletRequestParameterException ex) {
        log.warn("缺少请求参数 name={}", ex.getParameterName());
        return error(ResultCode.BAD_REQUEST, "缺少必要参数：" + ex.getParameterName());
    }

    /** 参数类型不匹配，例如把非数字传给 ID 字段 */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        log.warn("参数类型不正确 name={} value={}", ex.getName(), ex.getValue());
        return error(ResultCode.BAD_REQUEST, "参数格式不正确：" + ex.getName());
    }

    /** 请求体不是合法 JSON 或字段类型无法转换 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleNotReadable(HttpMessageNotReadableException ex) {
        log.warn("请求体解析失败 message={}", ex.getMessage());
        return error(ResultCode.BAD_REQUEST, "请求体格式不正确");
    }

    /** 请求方法不支持 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        log.warn("请求方法不支持 method={}", ex.getMethod());
        return error(ResultCode.BAD_REQUEST, "请求方法不被支持：" + ex.getMethod());
    }

    /**
     * 上传文件超过 Spring 侧的兜底上限（{@code spring.servlet.multipart.max-file-size}）。
     *
     * <p>业务上的大小上限读 {@code sys_config} 的 {@code doc.maxUploadSizeMb}（见 FileService），
     * 这一层是更外层的兜底：请求还没进到业务代码就被拒了，所以提示里只能给出通用文案。
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
        log.warn("上传文件超过 Spring 兜底上限 message={}", ex.getMessage());
        return error(ResultCode.BAD_REQUEST, "上传文件超过系统允许的最大大小，请压缩后重试");
    }

    /** multipart 请求解析失败（请求体不完整、边界丢失等） */
    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiResponse<Void>> handleMultipart(MultipartException ex) {
        log.warn("multipart 请求解析失败 message={}", ex.getMessage());
        if (ex.getCause() instanceof MaxUploadSizeExceededException
                || ex instanceof MaxUploadSizeExceededException) {
            return error(ResultCode.BAD_REQUEST, "上传文件超过系统允许的最大大小，请压缩后重试");
        }
        return error(ResultCode.BAD_REQUEST, "上传请求解析失败，请重新选择文件后重试");
    }

    /**
     * 唯一索引冲突。表结构里 uk_ 开头的唯一索引是并发兜底手段（见 AGENTS.md 第 6 节），
     * 命中时说明并发写入撞车或业务上重复，按冲突返回而不是 500。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateKey(DuplicateKeyException ex, HttpServletRequest request) {
        log.warn("唯一约束冲突 uri={} message={}", request.getRequestURI(), ex.getMessage());
        return error(ResultCode.CONFLICT);
    }

    /** 外键约束等数据完整性问题，例如删除仍被引用的父记录 */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataIntegrity(DataIntegrityViolationException ex,
                                                                 HttpServletRequest request) {
        log.warn("数据完整性校验失败 uri={} message={}", request.getRequestURI(), ex.getMessage(), ex);
        return error(ResultCode.CONFLICT, "该数据仍被其他记录引用，或与现有数据冲突，操作未执行");
    }

    /** 路径没有匹配到任何控制器 */
    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ApiResponse<Void>> handleNotFound(Exception ex, HttpServletRequest request) {
        log.warn("接口不存在 uri={}", request.getRequestURI());
        return error(ResultCode.NOT_FOUND);
    }

    /** 兜底：未预期异常只记日志，响应里不出现异常类型与堆栈 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("系统异常 uri={}", request.getRequestURI(), ex);
        return error(ResultCode.INTERNAL_ERROR);
    }

    private ResponseEntity<ApiResponse<Void>> error(ResultCode resultCode) {
        return error(resultCode, resultCode.getMessage());
    }

    private ResponseEntity<ApiResponse<Void>> error(ResultCode resultCode, String message) {
        return error(resultCode.getCode(), message);
    }

    private ResponseEntity<ApiResponse<Void>> error(int code, String message) {
        return ResponseEntity.status(code).body(ApiResponse.error(code, message));
    }
}
