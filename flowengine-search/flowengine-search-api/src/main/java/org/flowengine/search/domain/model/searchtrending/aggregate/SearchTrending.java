package org.flowengine.search.domain.model.searchtrending.aggregate;

import lombok.Getter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 热门搜索聚合根
 *
 * @author 陈伟华
 */
@Getter
public class SearchTrending extends AggregateRoot<SearchTrending> {

    /** 关键词 */
    String keyword;

    /** 搜索次数 */
    Long searchCount;

    /** 最后搜索时间 */
    LocalDateTime lastSearchTime;

    /** 创建时间 */
    LocalDateTime createTime;

    /** 更新时间 */
    LocalDateTime updateTime;

    /** 删除标志 */
    String delFlag;

    /**
     * 包级私有全参构造器
     */
    SearchTrending(
            String id,
            String keyword,
            Long searchCount,
            LocalDateTime lastSearchTime,
            LocalDateTime createTime,
            LocalDateTime updateTime,
            String delFlag
    ) {
        this.id = Long.parseLong(id);
        this.keyword = keyword;
        this.searchCount = searchCount != null ? searchCount : 0L;
        this.lastSearchTime = lastSearchTime;
        this.createTime = createTime;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
    }

    /**
     * 默认无参构造器
     */
    public SearchTrending() {
        this.searchCount = 0L;
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建热门搜索
     */
    public static SearchTrending create(String keyword) {
        SearchTrending trending = new SearchTrending();
        trending.id = System.currentTimeMillis();
        trending.keyword = keyword;
        trending.searchCount = 1L;
        trending.lastSearchTime = LocalDateTime.now();
        trending.createTime = LocalDateTime.now();
        trending.updateTime = LocalDateTime.now();
        trending.delFlag = "0";
        return trending;
    }

    // ==================== 业务方法 ====================

    /**
     * 增加搜索次数
     */
    public void incrementSearchCount() {
        this.searchCount++;
        this.lastSearchTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 重置搜索次数
     */
    public void resetCount() {
        this.searchCount = 0L;
        this.updateTime = LocalDateTime.now();
    }

    // ==================== 状态判断方法 ====================

    public boolean isDeleted() {
        return "1".equals(this.delFlag);
    }

    public boolean isPopular(long threshold) {
        return this.searchCount != null && this.searchCount >= threshold;
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 暂不实现事件溯源功能
    }

    @Override
    protected Class<SearchTrending> getType() {
        return SearchTrending.class;
    }
}
