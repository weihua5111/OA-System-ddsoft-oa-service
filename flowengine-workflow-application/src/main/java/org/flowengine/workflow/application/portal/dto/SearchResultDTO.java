package org.flowengine.workflow.application.portal.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 全局搜索结果数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchResultDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 搜索关键词
     */
    private String keyword;

    /**
     * 搜索类型
     */
    private String searchType;

    /**
     * 总结果数
     */
    private long totalCount;

    /**
     * 工作流结果列表
     */
    private List<WorkflowSearchItem> workflows;

    /**
     * 文档结果列表
     */
    private List<DocumentSearchItem> documents;

    /**
     * 其他结果
     */
    private List<OtherSearchItem> others;

    /**
     * 搜索耗时（毫秒）
     */
    private Long costTime;

    /**
     * 工作流搜索结果项
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WorkflowSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private String procId;
        private String procName;
        private String procKey;
        private String procCategory;
        private String status;
        private String createTime;
        private String updateTime;
    }

    /**
     * 文档搜索结果项
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private Long id;
        private String title;
        private String content;
        private String docType;
        private String createBy;
        private String createTime;
        private Integer viewCount;
    }

    /**
     * 其他搜索结果项
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OtherSearchItem implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private String module;
        private String title;
        private String summary;
        private String url;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String keyword;
        private String searchType;
        private long totalCount;
        private List<WorkflowSearchItem> workflows;
        private List<DocumentSearchItem> documents;
        private List<OtherSearchItem> others;
        private Long costTime;

        public Builder keyword(String keyword) { this.keyword = keyword; return this; }
        public Builder searchType(String searchType) { this.searchType = searchType; return this; }
        public Builder totalCount(long totalCount) { this.totalCount = totalCount; return this; }
        public Builder workflows(List<WorkflowSearchItem> workflows) { this.workflows = workflows; return this; }
        public Builder documents(List<DocumentSearchItem> documents) { this.documents = documents; return this; }
        public Builder others(List<OtherSearchItem> others) { this.others = others; return this; }
        public Builder costTime(Long costTime) { this.costTime = costTime; return this; }

        public SearchResultDTO build() {
            return new SearchResultDTO(keyword, searchType, totalCount, workflows, documents, others, costTime);
        }
    }
}
