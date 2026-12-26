package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_test_sample 的持久化对象。 */
@Data
@TableName("audit_test_sample")
public class AuditTestSampleDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String testId;
    private String sampleNo;
    private String sampleDesc;
    private String evidenceId;
    private String result;
    private String exceptionNote;
    private LocalDateTime sampledAt;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
