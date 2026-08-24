package org.flowengine.portal.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户面板布局配置实体
 * 存储用户自定义的面板布局
 */
@Data
@Accessors(chain = true)
@TableName("sys_portal_user_layout")
public class PortalUserLayout implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String id;

    /**
     * 用户ID
     */
    @TableField("user_id")
    private Long userId;

    /**
     * 布局名称
     */
    private String layoutName;

    /**
     * 布局类型：home-首页、dashboard-仪表盘
     */
    private String layoutType;

    /**
     * 布局配置JSON
     * 包含面板列表、位置、尺寸等配置
     */
    private String layoutConfig;

    /**
     * 是否默认布局：0-否，1-是
     */
    @TableField("is_default")
    private String isDefault;

    /**
     * 状态
     */
    private String status;

    /**
     * 排序号
     */
    @TableField("sort_no")
    private Integer sortNo;

    /**
     * 备注
     */
    private String remark;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    @TableLogic(value = "0", delval = "1")
    private String delFlag;

    /**
     * 租户编码
     */
    private String tenantCode;
}
