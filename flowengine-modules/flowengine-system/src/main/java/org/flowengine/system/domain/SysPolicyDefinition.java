package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 策略定义（DSL + 版本 + 双人审批）。 */
@Data
@TableName("sys_policy_definition")
public class SysPolicyDefinition implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "policy_id", type = IdType.AUTO)
    private Long policyId;
    private String tenantId;
    private String code;
    private String version;
    private Integer priority;
    private String effect;
    private String dslJson;
    private String status;
    private String checksum;
    private Long createdBy;
    private Long approvedBy1;
    private Long approvedBy2;
    private LocalDateTime createdAt;
    private LocalDateTime activatedAt;
}