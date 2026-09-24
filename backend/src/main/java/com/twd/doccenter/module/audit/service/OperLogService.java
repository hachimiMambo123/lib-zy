package com.twd.doccenter.module.audit.service;

import com.twd.doccenter.common.constant.OperResult;
import com.twd.doccenter.common.web.ClientInfoUtils;
import com.twd.doccenter.module.audit.entity.SysOperLog;
import com.twd.doccenter.module.audit.mapper.SysOperLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 操作日志写入（关键写操作留痕，见 AGENTS.md 第 7 节）。
 *
 * <p>调用方显式传入模块名、业务类型与业务 ID，不接受整个请求体：
 * 请求体可能含密码等敏感内容，落库既不安全也没必要（表中 request_param 列保持为空）。
 *
 * <p>与登录日志同理，写日志失败只记 WARN，不影响已经完成的业务操作。
 *
 * <p>失败日志用 {@code REQUIRES_NEW} 单独开事务：业务写入失败会整体回滚，
 * 如果失败日志挂在同一个事务里，会跟着一起被回滚掉，等于"失败没留痕"。
 * 成功日志不另开事务——它随业务事务一起提交，业务回滚时不应留下一条"成功"的记录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperLogService {

    private static final int ERROR_MSG_MAX_LENGTH = 1000;

    private final SysOperLogMapper sysOperLogMapper;

    /** 记录一次成功的写操作 */
    public void recordSuccess(String moduleName, String bizType, Long bizId,
                              Long operatorUserId, String operatorName, HttpServletRequest request) {
        write(moduleName, bizType, bizId, operatorUserId, operatorName, OperResult.SUCCESS, null, request);
    }

    /** 记录一次失败的写操作，errorMsg 写清失败原因；独立事务，业务回滚也不影响这条记录 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(String moduleName, String bizType, Long bizId,
                              Long operatorUserId, String operatorName, String errorMsg,
                              HttpServletRequest request) {
        write(moduleName, bizType, bizId, operatorUserId, operatorName, OperResult.FAILURE, errorMsg, request);
    }

    private void write(String moduleName, String bizType, Long bizId, Long operatorUserId, String operatorName,
                       int operationResult, String errorMsg, HttpServletRequest request) {
        try {
            SysOperLog operLog = new SysOperLog();
            operLog.setModuleName(ClientInfoUtils.truncate(moduleName, 64));
            operLog.setBizType(ClientInfoUtils.truncate(bizType, 64));
            operLog.setBizId(bizId);
            operLog.setOperatorUserId(operatorUserId);
            operLog.setOperatorName(ClientInfoUtils.truncate(operatorName, 64));
            operLog.setRequestUri(ClientInfoUtils.truncate(request.getRequestURI(), 255));
            operLog.setRequestMethod(ClientInfoUtils.truncate(request.getMethod(), 16));
            operLog.setOperationResult(operationResult);
            operLog.setErrorMsg(ClientInfoUtils.truncate(errorMsg, ERROR_MSG_MAX_LENGTH));
            operLog.setIp(ClientInfoUtils.clientIp(request));
            sysOperLogMapper.insert(operLog);
        } catch (Exception ex) {
            log.warn("操作日志写入失败 module={} bizType={} bizId={} 原因={}", moduleName, bizType, bizId, ex.getMessage());
        }
    }
}
