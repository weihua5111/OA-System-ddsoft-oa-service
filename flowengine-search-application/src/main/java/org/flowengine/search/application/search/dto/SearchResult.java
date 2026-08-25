package org.flowengine.search.application.search.dto;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 搜索结果DTO
 *
 * @author 陈伟华
 */
public record SearchResult(
    /** 结果列表 */
    List<Object> results,

    /** 总数 */
    Long total,

    /** 当前页 */
    Integer page,

    /** 每页数量 */
    Integer pageSize,

    /** 各模块数量 */
    Map<String, Integer> moduleCountMap,

    /** 高亮关键词 */
    List<String> highlightKeywords
) implements Serializable {

    private static final long serialVersionUID = 1L;

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private List<Object> results;
        private Long total;
        private Integer page;
        private Integer pageSize;
        private Map<String, Integer> moduleCountMap;
        private List<String> highlightKeywords;

        public Builder results(List<Object> results) { this.results = results; return this; }
        public Builder total(Long total) { this.total = total; return this; }
        public Builder page(Integer page) { this.page = page; return this; }
        public Builder pageSize(Integer pageSize) { this.pageSize = pageSize; return this; }
        public Builder moduleCountMap(Map<String, Integer> moduleCountMap) { this.moduleCountMap = moduleCountMap; return this; }
        public Builder highlightKeywords(List<String> highlightKeywords) { this.highlightKeywords = highlightKeywords; return this; }

        public SearchResult build() {
            return new SearchResult(results, total, page, pageSize, moduleCountMap, highlightKeywords);
        }
    }
}
