package org.flowengine.search.domain.model.searchindex.aggregate;

import lombok.Getter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 搜索索引配置聚合根
 * <p>
 * 封装搜索索引配置的全部业务行为，确保索引配置实体的一致性。
 * 包括索引配置的创建、启用/禁用等功能。
 *
 * @author 陈伟华
 */
@Getter
public class SearchIndex extends AggregateRoot<SearchIndex> {

    /** 索引名称 */
    String indexName;

    /** 索引标签 */
    String indexLabel;

    /** 表名 */
    String tableName;

    /** 主键字段 */
    String pkField;

    /** 标题字段 */
    String titleField;

    /** 内容字段 */
    String contentFields;

    /** 搜索字段 */
    String searchFields;

    /** 排序字段 */
    String sortField;

    /** 搜索权重 */
    Integer searchWeight;

    /** 是否启用 */
    Boolean enabled;

    /** 创建时间 */
    LocalDateTime createTime;

    /** 更新时间 */
    LocalDateTime updateTime;

    /** 删除标志 */
    String delFlag;

    /**
     * 包级私有全参构造器
     */
    SearchIndex(
            String id,
            String indexName,
            String indexLabel,
            String tableName,
            String pkField,
            String titleField,
            String contentFields,
            String searchFields,
            String sortField,
            Integer searchWeight,
            Boolean enabled,
            LocalDateTime createTime,
            LocalDateTime updateTime,
            String delFlag
    ) {
        this.id = Long.parseLong(id);
        this.indexName = indexName;
        this.indexLabel = indexLabel;
        this.tableName = tableName;
        this.pkField = pkField;
        this.titleField = titleField;
        this.contentFields = contentFields;
        this.searchFields = searchFields;
        this.sortField = sortField;
        this.searchWeight = searchWeight != null ? searchWeight : 1;
        this.enabled = enabled != null ? enabled : true;
        this.createTime = createTime;
        this.updateTime = updateTime;
        this.delFlag = delFlag;
    }

    /**
     * 默认无参构造器
     */
    public SearchIndex() {
        this.searchWeight = 1;
        this.enabled = true;
    }

    // ==================== 静态工厂方法 ====================

    /**
     * 创建索引配置
     */
    public static SearchIndex create(
            String indexName,
            String indexLabel,
            String tableName,
            String pkField,
            String titleField,
            String searchFields
    ) {
        SearchIndex index = new SearchIndex();
        index.id = System.currentTimeMillis();
        index.indexName = indexName;
        index.indexLabel = indexLabel;
        index.tableName = tableName;
        index.pkField = pkField;
        index.titleField = titleField;
        index.searchFields = searchFields;
        index.searchWeight = 1;
        index.enabled = true;
        index.createTime = LocalDateTime.now();
        index.updateTime = LocalDateTime.now();
        index.delFlag = "0";
        return index;
    }

    // ==================== 业务方法 ====================

    /**
     * 启用索引
     */
    public void enable() {
        this.enabled = true;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 禁用索引
     */
    public void disable() {
        this.enabled = false;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 更新配置
     */
    public void updateConfig(
            String indexLabel,
            String titleField,
            String searchFields,
            String contentFields,
            Integer searchWeight
    ) {
        this.indexLabel = indexLabel;
        this.titleField = titleField;
        this.searchFields = searchFields;
        this.contentFields = contentFields;
        this.searchWeight = searchWeight;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 设置排序字段
     */
    public void setSortField(String sortField) {
        this.sortField = sortField;
        this.updateTime = LocalDateTime.now();
    }

    // ==================== 状态判断方法 ====================

    public boolean isEnabled() {
        return Boolean.TRUE.equals(this.enabled);
    }

    public boolean isDisabled() {
        return !isEnabled();
    }

    public boolean isDeleted() {
        return "1".equals(this.delFlag);
    }

    @Override
    public void applyEvent(DomainEvent event) {
        // 暂不实现事件溯源功能
    }

    @Override
    protected Class<SearchIndex> getType() {
        return SearchIndex.class;
    }
}