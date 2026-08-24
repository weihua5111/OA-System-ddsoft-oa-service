package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 订单广告配置实体
 * 存储订单页面轮播图、应用选择、动态数据等配置
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_order_setting")
public class OrderSettingEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 上轮播图URL
     */
    private String carouselUpper;

    /**
     * 下轮播图URL
     */
    private String carouselBelow;

    /**
     * 选择的应用程序列表（JSON格式）
     */
    private String applicationList;

    /**
     * 选择的应用程序名称
     */
    private String applicationName;

    /**
     * 动态数据配置（JSON格式）
     */
    private String dynamicData;

    /**
     * 订单提示文字
     */
    private String orderTips;

    /**
     * 客服电话
     */
    private String servicePhone;

    /**
     * 是否显示客服入口
     */
    private String showService;

    /**
     * 备注
     */
    private String remark;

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
    private LocalDateTime createTime;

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
     * 删除标志，0-未删除，1-已删除
     */
    @TableLogic
    private String delFlag;

    /**
     * 乐观锁版本
     */
    @Version
    private Integer version;
}

