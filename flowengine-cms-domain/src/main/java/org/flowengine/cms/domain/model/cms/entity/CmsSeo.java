package org.flowengine.cms.domain.model.cms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

/**
 * SEO配置实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CmsSeo extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public CmsSeo() {
    }

    public CmsSeo(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 页面标识 */
    private String pageKey;

    /** 页面标题 */
    private String pageTitle;

    /** SEO标题 */
    private String seoTitle;

    /** SEO关键字 */
    private String seoKeywords;

    /** SEO描述 */
    private String seoDescription;

    /** 删除标记 */
    @TableLogic
    private String delFlag;
}