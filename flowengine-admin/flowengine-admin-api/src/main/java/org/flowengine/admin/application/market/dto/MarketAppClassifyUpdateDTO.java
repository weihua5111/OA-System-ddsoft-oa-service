package org.flowengine.admin.application.market.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 应用市场-应用分类更新DTO
 *
 * @author 陈伟华
 */
@Data
public class MarketAppClassifyUpdateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 分类ID */
    private Long id;

    /** 父分类ID */
    private Long parentId;

    /** 分类名称 */
    private String name;

    /** 分类编码 */
    private String code;

    /** 分类图标 */
    private String icon;

    /** 排序 */
    private Integer sort;

    /** 状态：0-禁用，1-启用 */
    private String status;

    /** 备注 */
    private String remark;
}
