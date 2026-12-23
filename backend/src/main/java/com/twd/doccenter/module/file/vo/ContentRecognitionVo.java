package com.twd.doccenter.module.file.vo;

import lombok.Data;

/** Upload-time metadata suggestions extracted from a document. */
@Data
public class ContentRecognitionVo {
    private Long fileId;
    private String docName;
    private String docNo;
    private String effectiveDate;
    private Long suggestedCategoryId;
    private String suggestedCategoryName;
    private String message;
}
