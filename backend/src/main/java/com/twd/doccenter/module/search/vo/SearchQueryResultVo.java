package com.twd.doccenter.module.search.vo;
import java.util.List;
public record SearchQueryResultVo(String answer, boolean answerAvailable, String retrievalMode, String message, List<SearchSourceVo> sources) { }
