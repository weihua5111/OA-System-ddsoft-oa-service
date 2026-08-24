package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 产品项 BO
 * 对应前端 ProductItem 类型
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OaProductItemBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 产品ID */
    private String productId;

    /** 产品项名称 */
    @NotBlank(message = "产品项名称不能为空")
    @Size(max = 100, message = "产品项名称长度不能超过100个字符")
    private String name;

    /** 分类ID */
    private String categoryId;

    /** 规格/规格内容 */
    private String specifications;

    /** 价格 */
    private java.math.BigDecimal price;

    /** 原价 */
    private java.math.BigDecimal originalPrice;

    /** 单位 */
    private String unit;

    /** 库存 */
    private Integer stock;

    /** 备注 */
    private String remark;

    /** 排序 */
    private Integer sort;

    /** 状态: 0-禁用 1-启用 */
    private Integer status;
}
