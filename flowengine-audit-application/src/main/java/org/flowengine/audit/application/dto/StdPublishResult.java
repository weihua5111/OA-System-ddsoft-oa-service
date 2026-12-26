package org.flowengine.audit.application.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 手册发布校验 / 发布结果。缺失条目只回传前 50 条，missingCount 为全量总数。
 */
@Data
public class StdPublishResult {

    private String handbookId;

    private boolean published;

    private long totalItems;

    private long missingCount;

    private String snapshotHash;

    private List<MissingItem> missing = new ArrayList<>();

    @Data
    public static class MissingItem {

        private String serialNo;

        private String bizItemName;

        private List<String> reasons;

        public MissingItem(String serialNo, String bizItemName, List<String> reasons) {
            this.serialNo = serialNo;
            this.bizItemName = bizItemName;
            this.reasons = reasons;
        }
    }
}
