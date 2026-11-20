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
 * ct_view 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_view", autoResultMap = true)
public class CtViewPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 负责人ID */
    private Long ownerId;

    /** 名称 */
    private String name;

    /** 作用域 */
    private String scope;

    /** 视图类型 */
    private String viewType;

    /** 查询条件（jsonb） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String queryJson;

    /** 任务集ID */
    private Long setId;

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
