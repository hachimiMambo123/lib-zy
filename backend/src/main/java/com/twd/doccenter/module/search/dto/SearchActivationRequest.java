package com.twd.doccenter.module.search.dto;
import jakarta.validation.constraints.NotNull;
public record SearchActivationRequest(@NotNull(message="请选择启用状态") Boolean enabled, boolean cloudTransferConfirmed) { }
