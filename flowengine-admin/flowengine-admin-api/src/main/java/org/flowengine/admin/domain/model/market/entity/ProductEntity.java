package org.flowengine.admin.domain.model.market.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品实体
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("fe_product")
public class ProductEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 产品编码 */
    private String productCode;

    /** 产品名称 */
    private String productName;

    /** 分类ID */
    private Long categoryId;

    /** 产品副标题 */
    private String subtitle;

    /** 产品描述 */
    private String description;

    /** 封面图片 */
    private String coverImage;

    /** 图片列表(JSON数组) */
    private String images;

    /** 单位 */
    private String unit;

    /** 划线价格 */
    private BigDecimal originalPrice;

    /** 售价 */
    private BigDecimal price;

    /** 成本价 */
    private BigDecimal costPrice;

    /** 库存数量 */
    private Integer stock;

    /** 销量 */
    private Integer sales;

    /** 状态：draft-草稿，online-已上线，offline-已下线 */
    private String status;

    /** 上线时间 */
    private LocalDateTime onlineTime;

    /** 下线时间 */
    private LocalDateTime offlineTime;

    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    public static final String STATUS_DRAFT = "draft";
    public static final String STATUS_ONLINE = "online";
    public static final String STATUS_OFFLINE = "offline";
}
