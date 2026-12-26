package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_evaluation_section 的持久化对象。 */
@Data
@TableName("audit_evaluation_section")
public class AuditEvaluationSectionDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String reportId;
    private Integer sectionNo;
    private String title;
    private String content;
    private String dataBlockJson;
    private Integer sort;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
