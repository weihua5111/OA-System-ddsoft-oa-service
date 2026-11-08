package org.flowengine.superform.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 超级表单实例操作日志实体
 * <p>
 * 20261108-chenweihua：新增操作日志——记录主表表单字段与各业务页签数据的
 * 新建/编辑/删除，以及实例的访问与分享。
 * 表结构见 script/ddl/postgresql/migrations/V20261108_03__super_form_collab_extend.sql。
 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance_log")
public class SuperFormInstanceLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 超级表单实例ID */
    private Long instanceId;

    /** 操作类型（create/update/delete/view/share） */
    private String action;

    /** 操作对象类型（main=主表表单 record=业务记录 table=超级表格行 instance=实例） */
    private String targetType;

    /** 操作对象ID（可空） */
    private String targetId;

    /** 操作对象名称（可空） */
    private String targetName;

    /** 补充说明（JSON 文本或文本描述） */
    private String detail;

    /** 操作人用户ID */
    private String operatorId;

    /** 操作人姓名 */
    private String operatorName;

    /** 操作时间 */
    private LocalDateTime createTime;
}
