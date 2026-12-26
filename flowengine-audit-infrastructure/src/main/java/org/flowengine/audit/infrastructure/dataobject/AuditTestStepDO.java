package org.flowengine.audit.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 表 audit_test_step 的持久化对象。 */
@Data
@TableName("audit_test_step")
public class AuditTestStepDO {

    @TableId(type = IdType.INPUT)
    private String id;
    private String orgId;
    private String testId;
    private Integer stepNo;
    private String procedure;
    private String expectedResult;
    private String actualResult;
    private String result;
    private String remark;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;
    private Integer version;
    private Integer isDeleted;
}
