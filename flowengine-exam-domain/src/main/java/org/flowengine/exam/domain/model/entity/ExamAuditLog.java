package org.flowengine.exam.domain.model.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

/**
 * 考试管理-exam_audit_log 实体（标量列 + data JSON，见 ExamBaseEntity）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Accessors(chain = true)
@TableName("exam_audit_log")
public class ExamAuditLog extends ExamBaseEntity {

    /** 操作人 */
    private String actor;

    /** 角色 */
    private String role;

    /** 动作 */
    private String action;

    /** 操作时间戳 */
    private Long logTime;
}
