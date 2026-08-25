package org.flowengine.market.admin.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品价格方案 VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class OaProductPriceVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 选择的产品ID */
    private String productId;

    /** 产品价格类型 */
    private String productPriceType;

    /** 选择的产品名称 */
    private String productName;

    /** 选择的版本ID */
    private String versionId;

    /** 选择的版本名称 */
    private String versionName;

    /** 用户星级开关: 0-关 1-开 */
    private String userStarRatingSwitch;

    /** 版本开关: 0-关 1-开 */
    private String versionSwitch;

    /** 规格内容(JSON) */
    private String content;

    /** 星级系数内容(JSON) */
    private String starRatingContent;

    /** 计价器名称 */
    private String name;

    /** URL */
    private String url;

    /** 是否免登录: 0-否 1-是 */
    private String isLogin;

    /** 状态: 0-上线 1-下线 */
    private Integer status;

    /** 多个文案URL */
    private String copyWritingUrl;

    /** 购物车文案开关: 0-关 1-开 */
    private Integer shoppingCartSwitch;

    /** 购物车文案 */
    private String shoppingCartWriting;

    /** 立即购买文案开关: 0-关 1-开 */
    private Integer buyNowSwitch;

    /** 立即购买文案 */
    private String buyNowWriting;

    /** 自定义按钮文案 */
    private String customButtonWriting;

    /** 自定义按钮开关: 0-关 1-开 */
    private Integer customButtonSwitch;

    /** 独立介绍图开关: 0-关 1-开 */
    private Integer indepenImageSwitch;

    /** 独立介绍图 */
    private String indepenImage;

    /** 促销信息 */
    private String promotionInformation;

    /** 商品简介 */
    private String description;

    /** 运营人员ID */
    private String operateUserId;

    /** 运营人员名称 */
    private String operateUserName;

    /** 核销人员ID */
    private String writeOffUserId;

    /** 核销人员名称 */
    private String writeOffUserName;

    /** 可退款天数 */
    private String refundableDays;

    /** 线下付款通知邮箱 */
    private String paymentNotificationEmail;

    /** 客服ID */
    private String customerServiceId;

    /** 客服名称 */
    private String customerServiceName;

    /** 菜单ID */
    private String menuId;

    /** 优惠价开关: 0-关 1-开 */
    private Integer preferentialPriceSwitch;

    /** 市场价开关: 0-关 1-开 */
    private Integer marketPriceSwitch;

    /** 优惠价文案 */
    private String preferentialPriceCopywriting;

    /** 市场价文案 */
    private String marketPriceCopywriting;

    /** 优惠价提示文案 */
    private String preferentialPricePromptCopywriting;

    /** 市场价提示文案 */
    private String marketPricePromptCopywriting;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 计算价格 */
    private BigDecimal calculatedPrice;

    /** 计算优惠价 */
    private BigDecimal preferentialPrice;
}
