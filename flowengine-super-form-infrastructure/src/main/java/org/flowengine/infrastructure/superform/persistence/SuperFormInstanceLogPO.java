package org.flowengine.infrastructure.superform.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** super_form_instance_log 持久化对象（M4 super-form 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("super_form_instance_log")
public class SuperFormInstanceLogPO {

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 超级表单实例ID */
    private Long instanceId;

    /** 操作类型（create/update/delete/view/share） */
    private String action;

    /** 操作对象类型（main/record/table/comment/instance） */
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
