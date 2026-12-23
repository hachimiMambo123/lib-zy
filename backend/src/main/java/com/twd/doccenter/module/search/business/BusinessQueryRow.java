package com.twd.doccenter.module.search.business;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class BusinessQueryRow {
    private String type;
    private Long documentId;
    private String documentNo;
    private String documentName;
    private String versionNo;
    private String status;
    private LocalDateTime time;
    private String detail;
}
