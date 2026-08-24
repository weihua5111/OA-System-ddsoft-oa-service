package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

import java.math.BigDecimal;

/**
 * 产品版本 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OaProductVersionBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 版本名称 */
    @NotBlank(message = "版本名称不能为空")
    @Size(max = 100, message = "版本名称长度不能超过100个字符")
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
}
