package com.twd.doccenter.module.search.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data
@TableName("doc_search_chunk")
public class DocSearchChunk {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long documentId;
    private Long versionId;
    private Integer chunkNo;
    private String chunkText;
    private String contentHash;
    private String locator;
    private String fingerprint;
}
