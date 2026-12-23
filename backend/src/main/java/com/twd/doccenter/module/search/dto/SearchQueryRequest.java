package com.twd.doccenter.module.search.dto;
import jakarta.validation.constraints.*;
public record SearchQueryRequest(@NotBlank(message="请输入问题") @Size(max=1000,message="问题不能超过 1000 个字符") String question) { }
