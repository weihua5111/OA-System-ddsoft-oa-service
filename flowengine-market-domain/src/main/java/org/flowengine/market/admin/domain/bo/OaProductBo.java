package org.flowengine.market.admin.domain.bo;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.page.PageQuery;

/**
 * 产品 BO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OaProductBo extends PageQuery {

    /** 主键ID */
    private String id;

    /** 公司名称 */
    private String companyName;

    /** 栏目名称 */
    private String columnName;

    /** 产品类型 */
    private String productType;

    /** 介绍图 */
    private String introduceImg;

    /** 产品名称 */
    @Size(max = 200, message = "产品名称长度不能超过200个字符")
    private String productName;

    /** 子分类 */
    private String sonType;

    /** URL */
    private String url;

    /** 描述 */
    private String des;

    /** 版本介绍(JSON) */
    private String versionIntroduction;

    /** 版本差别介绍(JSON) */
    private String introductionVersionDifferences;

    /** 是否免登录: 0-否 1-是 */
    private String isLogin;

    /** 列表展示的版本 */
    private String version;

    /** 菜单ID */
    private String menuId;

    /** 类型 */
    private String type;

    /** 客服ID */
    private String customerServiceId;

    /** 客服名称 */
    private String customerServiceName;

    /** 状态: 0-下架 1-上架 */
    private Integer status;

    /** 分类ID */
    private String categoryId;

    /** 排序 */
    private Integer sort;
}
