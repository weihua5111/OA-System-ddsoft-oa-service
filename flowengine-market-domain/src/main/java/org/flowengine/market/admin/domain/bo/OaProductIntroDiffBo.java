package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 产品自定义配置 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OaProductIntroDiffBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 标题 */
    @Size(max = 200, message = "标题长度不能超过200个字符")
    private String title;

    /** 排序 */
    private Integer sort;

    /** 介绍 */
    private String info;

    /** 功能列表(JSON) */
    private String functionList;

    /** 产品ID */
    private String productId;
}
