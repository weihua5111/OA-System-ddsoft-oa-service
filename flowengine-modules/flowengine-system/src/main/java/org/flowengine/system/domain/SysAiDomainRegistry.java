package org.flowengine.system.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

/**
 * AI 接入域台账（业务系统接入登记）：仅承载人工维护的元数据。
 * 20261226-chenweihua：domain_code 与 Action 前缀一致；调用量等运行指标不在此表。
 */
@Data
@TableName("sys_ai_domain_registry")
public class SysAiDomainRegistry implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "registry_id", type = IdType.AUTO) private Long registryId;
    private String tenantId;
    private String domainCode;
    private String systemName;
    private String deptName;
    private String bizOwner;
    private String techOwner;
    private String stage;
    private String maxRisk;
    private String accessModes;
    private String dataScope;
    private String sensitiveLevel;
    private Boolean allowExternal;
    private Integer qpsLimit;
    private Integer dailyQuota;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private String remark;
    private Long createdBy;
    private Long updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
