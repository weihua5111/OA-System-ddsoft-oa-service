package org.flowengine.admin.application.market.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 应用市场-应用分页查询DTO
 *
 * @author 陈伟华
 */
@Data
public class MarketAppPageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 应用分组 */
    private String appGroup;

    /** 是否精品 */
    private String boutique;

    /** 是否推荐 */
    private String recommend;

    /** 应用名称(搜索) */
    private String appName;

    /** 选项(预留) */
    private String option;

    /** 状态 */
    private String status;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页数量 */
    private Integer pageSize = 10;
}
