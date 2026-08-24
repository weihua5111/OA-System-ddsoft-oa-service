package org.flowengine.search.domain.model.searchhistory.aggregate;

import lombok.Getter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 搜索历史聚合根
 *
 * @author 陈伟华
 */
@Getter
public class SearchHistory extends AggregateRoot<SearchHistory> {

    /** 用户ID */
    String userId;

    /** 搜索关键词 */
    String keyword;

    /** 来源模块 */
    String sourceModule;

    /** 搜索类型 */
    String searchType;

    /** 结果数量 */
    Integer resultCount;

    /** 搜索耗时(毫秒) */
    Long searchDuration;

    /** 搜索时间 */
    LocalDateTime searchTime;

    /** 创建时间 */
    LocalDateTime createTime;

    /** 删除标志 */
    String delFlag;

    /**
     * 包级私有全参构造器
     */
    SearchHistory(
            String id,
            String userId,
            String keyword,
            String sourceModule,
            String searchType,
            Integer resultCount,
            Long searchDuration,
            LocalDateTime searchTime,
            LocalDateTime createTime,
            String delFlag
    ) {
        this.id = Long.parseLong(id);
        this.userId = userId;
        this.keyword = keyword;
        this.sourceModule = sourceModule;
        this.searchType = searchType;
        this.resultCount = resultCount;
        this.searchDuration = searchDuration;
        this.searchTime = searchTime;
        this.createTime = createTime;
        this.delFlag = delFlag;
    }

    /**
     * 默认无参构造器
     */
    public SearchHistory() {
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建搜索历史记录
     */
    public static SearchHistory create(
            String userId,
            String keyword,
            String sourceModule,
            String searchType,
            Integer resultCount,
            Long searchDuration
    ) {
        SearchHistory history = new SearchHistory();
        history.id = System.currentTimeMillis();
        history.userId = userId;
        history.keyword = keyword;
        history.sourceModule = sourceModule;
        history.searchType = searchType;
        history.resultCount = resultCount;
        history.searchDuration = searchDuration;
        history.searchTime = LocalDateTime.now();
        history.createTime = LocalDateTime.now();
        history.delFlag = "0";
        return history;
    }

    // ==================== 业务方法 ====================

    /**
     * 更新搜索结果
     */
    public void updateResult(Integer resultCount, Long searchDuration) {
        this.resultCount = resultCount;
        this.searchDuration = searchDuration;
    }

    // ==================== 状态判断方法 ====================

    public boolean isDeleted() {
        return "1".equals(this.delFlag);
    }

    public boolean hasResults() {
        return this.resultCount != null && this.resultCount > 0;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 暂不实现事件溯源功能
    }

    @Override
    protected Class<SearchHistory> getType() {
        return SearchHistory.class;
    }
}
