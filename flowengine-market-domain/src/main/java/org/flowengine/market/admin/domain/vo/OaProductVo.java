package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 产品 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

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

    /** 分类名称 */
    private String categoryName;

    /** 排序 */
    private Integer sort;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 版本列表 */
    private List<OaProductVersionVo> versionList;

    /** 价格方案列表 */
    private List<OaProductPriceVo> priceList;
}
