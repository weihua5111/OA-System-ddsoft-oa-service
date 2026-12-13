package org.flowengine.configuration.infrastructure.configuration.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** sys_app_icon 持久化对象（M4 configuration 批：表映射注解只允许出现在基础设施侧，注解与列集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("sys_app_icon")
public class AppIconPO {

    /** 图标ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 图标名称 */
    private String name;

    /** 图标URL */
    private String iconUrl;

    /** 背景色 */
    private String backgroundColor;

    /** 跳转URL */
    private String jumpUrl;

    /** 打开方式 */
    private String openMode;

    /** 排序号 */
    private Integer sortOrder;

    /** 状态 */
    private Integer status;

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

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编号 */
    private String tenantCode;
}
