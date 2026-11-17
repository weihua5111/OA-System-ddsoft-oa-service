package org.flowengine.partner.procurement.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 采购流程审计（契约 06 卷 §6.10，表 fe_tender_audit，附录 A.100.25 AuditEntry）。
 * 20261117-chenweihua：只增不改不删；成功与拦截都写。actor 从 token 派生（不接收客户端自报）。
 * at 带小时 yyyy-MM-dd HH:mm:ss；result success/blocked。附录未列 version。
 */
@Data
@Accessors(chain = true)
public class FeTenderAudit implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 操作时间 yyyy-MM-dd HH:mm:ss */
    private String at;

    private String actor;

    private String role;

    /** 中文动作名 */
    private String action;

    private String target;

    private String result;

    private String ip;

    private String traceId;

    @JsonIgnore
    private String remark;
    @JsonIgnore
    private String delFlag;
    @JsonIgnore
    private String tenantId;
    @JsonIgnore
    private String createBy;
    @JsonIgnore
    private LocalDateTime createTime;
    @JsonIgnore
    private String updateBy;
    @JsonIgnore
    private LocalDateTime updateTime;
}