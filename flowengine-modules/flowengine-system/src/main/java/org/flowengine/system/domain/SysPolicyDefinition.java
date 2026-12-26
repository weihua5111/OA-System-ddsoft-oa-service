package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;

/** 策略定义（DSL + 版本 + 双人审批）。 */
@Data
@TableName(value = "sys_policy_definition", autoResultMap = true)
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
    @TableField(typeHandler = JsonbTypeHandler.class) private String dslJson;
    private String status;
    private String checksum;
    private Long createdBy;
    @TableField("approved_by_1") private Long approvedBy1;
    @TableField("approved_by_2") private Long approvedBy2;
    private LocalDateTime createdAt;
    private LocalDateTime activatedAt;
}