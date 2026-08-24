package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 门户布局VO
 */
@Data
public class PortalLayoutVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 布局ID */
    private String id;

    /** 用户ID */
    private Long userId;

    /** 布局名称 */
    private String layoutName;

    /** 布局类型 */
    private String layoutType;

    /** 布局配置JSON */
    private String layoutConfig;

    /** 是否默认 */
    private String isDefault;

    /** 状态 */
    private String status;

    /** 排序号 */
    private Integer sortNo;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private String createTime;

    /** 更新时间 */
    private String updateTime;
}
