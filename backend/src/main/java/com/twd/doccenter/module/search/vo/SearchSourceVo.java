package com.twd.doccenter.module.search.vo;
public record SearchSourceVo(String citationId, Long documentId, String documentNo, String documentName,
                             Long versionId, String versionNo, Long chunkId, String locator, String snippet, double score) { }
