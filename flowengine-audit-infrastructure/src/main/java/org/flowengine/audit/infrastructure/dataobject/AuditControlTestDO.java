package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 表 audit_control_test 的持久化对象。 */
@Data
@TableName("audit_control_test")
public class AuditControlTestDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String orgName;
    private String code;
    private String controlId;
    private String controlCode;
    private String controlName;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private String testType;
    private String method;
    private Integer populationSize;
    private Integer sampleSize;
    private String confidenceLevel;
    private String seed;
    private String conclusion;
    private String conclusionNote;
    private Integer isKeyControl;
    private Integer deficiencyCandidate;
    private String deficiencyId;
    private String testerId;
    private String testerName;
    private String reviewerId;
    private String reviewerName;
    private String status;
    private Integer deviationCount;
    private LocalDate nextTestAt;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
