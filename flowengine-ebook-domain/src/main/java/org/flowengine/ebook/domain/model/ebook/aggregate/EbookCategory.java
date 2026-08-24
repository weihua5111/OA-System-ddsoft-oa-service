package org.flowengine.ebook.domain.model.ebook.aggregate;

import lombok.Getter;
import lombok.Setter;
import org.flowengine.domain.AggregateRoot;
import org.flowengine.domain.event.DomainEvent;

import java.time.LocalDateTime;

/**
 * 电子书分类
 */
@Getter
@Setter
public class EbookCategory extends AggregateRoot<EbookCategory> {

    /**
     * 父分类ID
     */
    private Long parentId;

    /**
     * 分类名称
     */
    private String name;

    /**
     * 分类编码
     */
    private String code;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 图标
     */
    private String icon;

    /**
     * 状态（0禁用/1启用）
     */
    private Integer status;

    /**
     * 电子书数量
     */
    private Integer ebookCount;

    /**
     * 创建者
     */
    private String createBy;

    /**
     * 更新者
     */
    private String updateBy;

    /**
     * 删除标志（0存在/1删除）
     */
    private Integer delFlag;

    /**
     * 租户ID
     */
    private Long tenantId;

    @Override
    public void applyEvent(DomainEvent event) {
    }

    @Override
    protected Class<EbookCategory> getType() {
        return EbookCategory.class;
    }
}