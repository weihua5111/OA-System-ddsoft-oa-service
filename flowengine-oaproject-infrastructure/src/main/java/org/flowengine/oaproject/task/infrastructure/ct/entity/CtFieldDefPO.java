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
 * ct_field_def 持久化实体（ct 重构 T0-02，字段与 V20261116_32/33 逐列一致）
 */
@Data
@TableName(value = "ct_field_def", autoResultMap = true)
public class CtFieldDefPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键（雪花ID） */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 方案ID */
    private Long schemeId;

    /** 字段键 */
    private String fieldKey;

    /** 变更字段 */
    private String fieldName;

    /** 字段类型 */
    private String fieldType;

    /** 是否必填 */
    private Integer required;

    /** 选项（jsonb） */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String options;

    /** 可见角色 */
    private String visibleRoles;

    /** 排序 */
    private Integer sortOrder;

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
