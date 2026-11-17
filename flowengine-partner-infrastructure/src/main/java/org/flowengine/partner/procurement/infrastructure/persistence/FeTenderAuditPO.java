package org.flowengine.partner.procurement.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 采购流程审计持久化对象（fe_tender_audit，迁移 58）。20261117-chenweihua：只增不改不删；at timestamp；
 * actor 从 token 派生；result success/blocked；ip/trace_id 链路。附录未列 version。零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_tender_audit")
public class FeTenderAuditPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private LocalDateTime at;
    private String actor;
    private String role;
    private String action;
    private String target;
    private String result;
    private String ip;
    private String traceId;
    private String remark;
    private String delFlag;
    private String tenantId;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
}