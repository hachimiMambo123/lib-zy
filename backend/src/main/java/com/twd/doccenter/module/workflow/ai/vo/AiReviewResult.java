package com.twd.doccenter.module.workflow.ai.vo;

import lombok.Data;
import java.util.List;

@Data
public class AiReviewResult {
    private String summary;
    private List<Hint> hints;

    @Data
    public static class Hint {
        private String text;
        private String evidence;
        private String location;
    }
}
