package org.flowengine.wiki.domain.model.wiki.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 词条分类实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WikiCategory extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public WikiCategory() {
    }

    public WikiCategory(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 分类名称 */
    private String categoryName;

    /** 分类编码 */
    private String categoryCode;

    /** 分类图标 */
    private String icon;

    /** 父级ID */
    private Long parentId;

    /** 排序 */
    private Integer sort;

    /** 分类描述 */
    private String description;

    /** 词条数量 */
    private Integer entryCount;

    /** 状态: 0-禁用 1-启用 */
    private String status;

    /** 删除标记 */
    @TableLogic
    private String delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 状态-启用 */
    public static final String STATUS_ENABLED = "1";

    /** 状态-禁用 */
    public static final String STATUS_DISABLED = "0";

    /**
     * 是否启用
     */
    public boolean isEnabled() {
        return STATUS_ENABLED.equals(status);
    }
}
