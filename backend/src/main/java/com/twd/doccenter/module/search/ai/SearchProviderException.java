package com.twd.doccenter.module.search.ai;

/** 只携带固定类别，禁止传播第三方响应、提示词或凭据。 */
public class SearchProviderException extends RuntimeException {
    public SearchProviderException(String category) { super(category); }
}
