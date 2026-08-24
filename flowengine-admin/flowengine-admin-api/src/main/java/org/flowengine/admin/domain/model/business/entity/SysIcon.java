package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 图标实体
 * 参考oa-jees…图标管理功能
 */
@Data
@Accessors(chain = true)
@TableName("sys_icon")
public class SysIcon implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 图标ID */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 图标名称 */
    private String name;

    /** 图标类型 */
    private String type;

    /** 图标颜色 */
    private String color;

    /** 图标长度 */
    private Integer iconLength;

    /** 图标宽度 */
    private Integer iconWidth;

    /** 图标URL */
    private String image;

    /** 操作类型：system系统图标/user用户上传 */
    private String operation;

    /** 上传用户ID */
    private Long userId;

    /** 上传用户名称 */
    private String userName;

    /** 收藏次数 */
    private Integer collectionCount;

    /** 状态：0-正常，1-禁用 */
    private String status;

    /** 图标分类 */
    private String category;

    /** 排序 */
    private Integer sort;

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

    /** 删除标志：0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    /** 备注 */
    private String remark;

    // ==================== 常量定义 ====================

    /** 操作类型：系统图标 */
    public static final String OPERATION_SYSTEM = "system";

    /** 操作类型：用户上传 */
    public static final String OPERATION_USER = "user";

    /** 状态：正常 */
    public static final String STATUS_NORMAL = "0";

    /** 状态：禁用 */
    public static final String STATUS_DISABLED = "1";
}

