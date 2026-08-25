package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品版本 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductVersionVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 版本名称 */
    private String name;

    /** 价格颜色 */
    private String priceColor;

    /** 备注 */
    private String comment;

    /** 推荐: 0-推荐 1-不推荐 */
    private String recommend;

    /** 版本介绍URL */
    private String url;

    /** 参考价 */
    private BigDecimal referencePrice;

    /** 版本促销文案 */
    private String copywriting;

    /** 介绍图 */
    private String introduction;

    /** 按钮列表(JSON) */
    private String btnList;

    /** 购买成功显示(JSON) */
    private String sucessList;

    /** 参数(JSON) */
    private String parameter;

    /** 产品ID */
    private String productId;

    /** 文件列表(JSON) */
    private String fileList;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
