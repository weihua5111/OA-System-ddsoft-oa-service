package org.flowengine.audit.domain.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 组织流程主实体（流程库）：编号、名称、条线、流程图、关键节点、输入输出、涉及系统、owner、版本。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class OrgProcess extends AuditEntity {

    private String orgName;

    private String code;

    private String name;

    /** PURCHASE 采购 / SALES 销售 / TREASURY 资金 / ASSET 资产 / HR 人力 / FINANCE 财务报告 / IT 信息系统 / COMPLIANCE 合同合规 / OTHER 其他 */
    private String businessLine;

    private String flowChartFile;

    private String flowChartUrl;

    private String keyNodes;

    private String inputDesc;

    private String outputDesc;

    private String involvedSystems;

    private String ownerId;

    private String ownerName;

    private Integer versionNo;

    /** DRAFT 草稿 / ACTIVE 在用 / ARCHIVED 归档 */
    private String status;

    private String remark;
}
