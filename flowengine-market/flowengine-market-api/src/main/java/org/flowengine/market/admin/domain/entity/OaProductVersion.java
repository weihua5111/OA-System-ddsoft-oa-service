package org.flowengine.market.admin.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 产品版本实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_product_version")
public class OaProductVersion implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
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
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    @TableLogic
    private Integer delFlag;
}
