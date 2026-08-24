package org.flowengine.workflow.application.portal.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 搜索收藏数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SearchFavoriteDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String userId;
    private String keyword;
    private String name;
    private String searchType;
    private String filterParams;
    private String remark;
    private Integer sortOrder;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private String userId;
        private String keyword;
        private String name;
        private String searchType;
        private String filterParams;
        private String remark;
        private Integer sortOrder;
        private LocalDateTime createTime;
        private LocalDateTime updateTime;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder userId(String userId) { this.userId = userId; return this; }
        public Builder keyword(String keyword) { this.keyword = keyword; return this; }
        public Builder name(String name) { this.name = name; return this; }
        public Builder searchType(String searchType) { this.searchType = searchType; return this; }
        public Builder filterParams(String filterParams) { this.filterParams = filterParams; return this; }
        public Builder remark(String remark) { this.remark = remark; return this; }
        public Builder sortOrder(Integer sortOrder) { this.sortOrder = sortOrder; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }
        public Builder updateTime(LocalDateTime updateTime) { this.updateTime = updateTime; return this; }

        public SearchFavoriteDTO build() {
            return new SearchFavoriteDTO(id, userId, keyword, name, searchType, filterParams, remark, sortOrder, createTime, updateTime);
        }
    }
}
