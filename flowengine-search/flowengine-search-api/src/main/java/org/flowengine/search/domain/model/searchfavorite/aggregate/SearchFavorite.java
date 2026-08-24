package org.flowengine.search.domain.model.searchfavorite.aggregate;

import lombok.Getter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 搜索收藏聚合根
 *
 * @author 陈伟华
 */
@Getter
public class SearchFavorite extends AggregateRoot<SearchFavorite> {

    /** 用户ID */
    String userId;

    /** 标题 */
    String title;

    /** 摘要 */
    String summary;

    /** 来源模块 */
    String sourceModule;

    /** 来源ID */
    String sourceId;

    /** 访问URL */
    String accessUrl;

    /** 标签 */
    String tags;

    /** 创建时间 */
    LocalDateTime createTime;

    /** 更新时间 */
    LocalDateTime updateTime;

    /** 删除标志 */
    String delFlag;

    /**
     * 包级私有全参构造器
     */
    SearchFavorite(
            String id,
            String userId,
            String title,
            String summary,
            String sourceModule,
            String sourceId,
            String accessUrl,
            String tags,
            LocalDateTime createTime,
            LocalDateTime updateTime,
            String delFlag
    ) {
        this.id = Long.parseLong(id);
        this.userId = userId;
        this.title = title;
        this.summary = summary;
        this.sourceModule = sourceModule;
        this.sourceId = sourceId;
        this.accessUrl = accessUrl;
        this.tags = tags;
        this.createTime = createTime;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
    }

    /**
     * 默认无参构造器
     */
    public SearchFavorite() {
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建收藏
     */
    public static SearchFavorite create(
            String userId,
            String title,
            String summary,
            String sourceModule,
            String sourceId,
            String accessUrl
    ) {
        SearchFavorite favorite = new SearchFavorite();
        favorite.id = System.currentTimeMillis();
        favorite.userId = userId;
        favorite.title = title;
        favorite.summary = summary;
        favorite.sourceModule = sourceModule;
        favorite.sourceId = sourceId;
        favorite.accessUrl = accessUrl;
        favorite.createTime = LocalDateTime.now();
        favorite.updateTime = LocalDateTime.now();
        favorite.delFlag = "0";
        return favorite;
    }

    // ==================== 业务方法 ====================

    /**
     * 更新收藏信息
     */
    public void update(String title, String summary, String tags) {
        this.title = title;
        this.summary = summary;
        this.tags = tags;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 添加标签
     */
    public void addTag(String tag) {
        if (this.tags == null || this.tags.isEmpty()) {
            this.tags = tag;
        } else {
            this.tags = this.tags + "," + tag;
        }
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 移除标签
     */
    public void removeTag(String tag) {
        if (this.tags != null && !this.tags.isEmpty()) {
            this.tags = this.tags.replace(tag, "").replace(",,", ",");
            if (this.tags.startsWith(",")) {
                this.tags = this.tags.substring(1);
            }
            if (this.tags.endsWith(",")) {
                this.tags = this.tags.substring(0, this.tags.length() - 1);
            }
        }
        this.updateTime = LocalDateTime.now();
    }

    // ==================== 状态判断方法 ====================

    public boolean isDeleted() {
        return "1".equals(this.delFlag);
    }

    public boolean hasTag(String tag) {
        return this.tags != null && this.tags.contains(tag);
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 暂不实现事件溯源功能
    }

    @Override
    protected Class<SearchFavorite> getType() {
        return SearchFavorite.class;
    }
}
