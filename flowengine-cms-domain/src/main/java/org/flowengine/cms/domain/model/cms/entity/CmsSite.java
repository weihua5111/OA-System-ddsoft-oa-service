package org.flowengine.cms.domain.model.cms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

/**
 * 站点聚合根实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CmsSite extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public CmsSite() {
    }

    public CmsSite(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 站点名称 */
    private String name;

    /** 站点标题 */
    private String title;

    /** 站点Logo */
    private String logo;

    /** 描述 */
    private String description;

    /** 关键字 */
    private String keywords;

    /** 主题 */
    private String theme;

    /** 版权信息 */
    private String copyright;

    /** 自定义首页视图 */
    private String customIndexView;

    /** 域名 */
    private String domain;

    /** 站点路径 */
    private String path;

    /** 默认站点ID */
    public static final Long DEFAULT_SITE_ID = 1L;

    public static final String TPL_BASE = "/templates/cms/front/themes";

    /**
     * 获取模板方案路径
     */
    public String getSolutionPath() {
        return TPL_BASE + "/" + (theme != null ? theme : "default");
    }

    /**
     * 是否为默认站点
     */
    public boolean isDefault() {
        return DEFAULT_SITE_ID.equals(getId());
    }
}