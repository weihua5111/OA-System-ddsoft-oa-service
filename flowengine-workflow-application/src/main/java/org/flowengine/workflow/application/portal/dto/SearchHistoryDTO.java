package org.flowengine.workflow.application.portal.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 搜索历史数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchHistoryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String userId;
    private String keyword;
    private String searchType;
    private String sourceModule;
    private Integer resultCount;
    private Integer clickCount;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private String userId;
        private String keyword;
        private String searchType;
        private String sourceModule;
        private Integer resultCount;
        private Integer clickCount;
        private LocalDateTime createTime;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder userId(String userId) { this.userId = userId; return this; }
        public Builder keyword(String keyword) { this.keyword = keyword; return this; }
        public Builder searchType(String searchType) { this.searchType = searchType; return this; }
        public Builder sourceModule(String sourceModule) { this.sourceModule = sourceModule; return this; }
        public Builder resultCount(Integer resultCount) { this.resultCount = resultCount; return this; }
        public Builder clickCount(Integer clickCount) { this.clickCount = clickCount; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }

        public SearchHistoryDTO build() {
            return new SearchHistoryDTO(id, userId, keyword, searchType, sourceModule, resultCount, clickCount, createTime);
        }
    }
}
