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
 * ct_transition 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_transition", autoResultMap = true)
public class CtTransitionPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 方案ID */
    private Long schemeId;

    /** 源状态码 */
    private String fromCode;

    /** 目标状态码 */
    private String toCode;

    /** 守卫规则（jsonb） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String guardJson;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 逻辑删除 0存在/1删除 */
    @TableLogic
    private Integer delFlag;

    /** 租户ID */
    private String tenantId;
}
