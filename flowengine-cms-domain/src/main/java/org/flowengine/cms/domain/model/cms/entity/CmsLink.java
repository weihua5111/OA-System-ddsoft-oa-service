package org.flowengine.cms.domain.model.cms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

/**
 * 友情链接实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CmsLink extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public CmsLink() {
    }

    public CmsLink(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 栏目ID */
    private Long categoryId;

    /** 链接名称 */
    private String name;

    /** 链接地址 */
    private String url;

    /** 链接Logo */
    private String logo;

    /** 排序 */
    private Integer sort;

    /** 是否新窗口打开 */
    private String target;

    /** 备注 */
    private String remarks;

    /** 删除标记 */
    @TableLogic
    private String delFlag;

    /**
     * 是否新窗口打开
     */
    public boolean isBlankTarget() {
        return "_blank".equals(target);
    }
}