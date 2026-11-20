package org.flowengine.oaproject.task.infrastructure.ct.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/**
 * ct_automation 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_automation", autoResultMap = true)
public class CtAutomationPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 名称 */
    private String name;

    /** 任务集ID */
    private Long setId;

    /** 触发类型 */
    private String triggerType;

    /** 触发配置（jsonb） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String triggerJson;

    /** 条件配置（jsonb） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String conditionJson;

    /** 动作配置（jsonb） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String actionJson;

    /** 是否启用 */
    private Integer enabled;

    /** 创建人 */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除 0存在/1删除 */
    @TableLogic
    private Integer delFlag;

    /** 租户ID */
    private String tenantId;
}
