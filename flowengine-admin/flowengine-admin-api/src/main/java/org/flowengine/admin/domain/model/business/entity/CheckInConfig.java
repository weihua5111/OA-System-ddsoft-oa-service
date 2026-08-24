package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 考勤配置实体
 * 参考若依考勤设置功能
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_checkin_config")
public class CheckInConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 配置类型，location-位置考勤，pc-PC考勤，remind-打卡提醒 */
    private String configType;

    /** 配置名称 */
    private String configName;

    /** 是否启用，0-禁用，1-启用 */
    private String enabled;

    // ==================== 位置考勤配置 ====================

    /** 考勤地址名称 */
    private String locationName;

    /** 考勤地址经度 */
    private BigDecimal longitude;

    /** 考勤地址纬度 */
    private BigDecimal latitude;

    /** 考勤范围(米) */
    private Integer rangeMeter;

    /** 考勤省份 */
    private String province;

    /** 考勤城市 */
    private String city;

    /** 考勤区域 */
    private String district;

    /** 详细地址 */
    private String address;

    // ==================== PC考勤配置 ====================

    /** PC考勤是否启用 */
    private String pcCheckinEnabled;

    /** PC考勤IP地址 */
    private String pcIpAddress;

    // ==================== 打卡提醒配置 ====================

    /** 提前提醒分钟数 */
    private Integer advanceMinutes;

    /** 滞后提醒分钟数 */
    private Integer delayMinutes;

    /** 提醒是否启用 */
    private String remindEnabled;

    // ==================== 打卡按钮配置 ====================

    /** 上班打卡按钮是否启用 */
    private String workInButtonEnabled;

    /** 下班打卡按钮是否启用 */
    private String workOutButtonEnabled;

    // ==================== 通用字段 ====================

    /** 关联部门ID(JSON数组) */
    private String deptIds;

    /** 关联用户ID(JSON数组) */
    private String userIds;

    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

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

    /** 删除标志，0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================

    /** 配置类型常量 */
    public static final String CONFIG_TYPE_LOCATION = "location";
    public static final String CONFIG_TYPE_PC = "pc";
    public static final String CONFIG_TYPE_REMIND = "remind";

    /** 启用状态常量 */
    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

