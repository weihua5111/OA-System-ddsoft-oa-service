package org.flowengine.admin.domain.model.market.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 价格实体
 * 对应前端价格管理模块 - index.vue
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_price")
public class PriceEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 价格ID (雪花ID)
     */
    @TableId(type = IdType.ASSIGN_ID)
    private String priceId;

    /**
     * 价格名称
     */
    private String name;

    /**
     * 产品ID
     */
    private String productId;

    /**
     * 选中产品ID
     */
    private String selectedProductId;

    /**
     * 选中版本ID
     */
    private String selectedVersionId;

    /**
     * 选中版本名称
     */
    private String selectedVersionName;

    /**
     * 产品名称
     */
    private String productName;

    /**
     * 版本名称
     */
    private String versionName;

    /**
     * 版本ID
     */
    private String versionId;

    /**
     * 规格参数 (JSON格式)
     */
    private String specifications;

    /**
     * 规格参数内容
     */
    private String specificationsContent;

    /**
     * 版本价格
     */
    private BigDecimal selectedVersionPrice;

    /**
     * 状态: 0-上线, 1-下线
     */
    private Integer state;

    /**
     * 允许购物车购买
     */
    private Boolean shoppingCart;

    /**
     * 允许立即购买
     */
    private Boolean buyNow;

    /**
     * 独立图片
     */
    private Boolean independentImage;

    /**
     * 用户系数 (JSON格式)
     */
    private String userCoefficient;

    /**
     * 退款天数
     */
    private Integer refundDays;

    /**
     * 支付通知邮箱
     */
    private String paymentNotificationEmail;

    /**
     * 产品参数 (JSON格式)
     */
    private String params;

    /**
     * 文案内容 (JSON格式)
     */
    private String copywriting;

    /**
     * 封面图片
     */
    private String coverImage;

    /**
     * 预览图片 (JSON格式)
     */
    private String previewImages;

    /**
     * 租户ID
     */
    private Long tenantId;

    /**
     * 创建者
     */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createDate;

    /**
     * 更新者
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 删除标志: 0-未删除, 1-已删除
     */
    @TableLogic
    private String delFlag;

    /**
     * 状态常量 - 上线
     */
    public static final int STATE_ONLINE = 0;

    /**
     * 状态常量 - 下线
     */
    public static final int STATE_OFFLINE = 1;
}

