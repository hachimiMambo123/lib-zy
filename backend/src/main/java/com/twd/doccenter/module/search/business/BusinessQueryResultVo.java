package com.twd.doccenter.module.search.business;

import java.util.List;

public record BusinessQueryResultVo(String intent, String summary, boolean supported, List<BusinessQueryRow> rows) {}
