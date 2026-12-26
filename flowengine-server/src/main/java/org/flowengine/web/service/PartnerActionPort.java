package org.flowengine.web.service;

import java.util.Map;

/**
 * 伙伴域 AI 原生执行层领域端口：伙伴管理 5 条核心 Action 的单一业务语义入口。
 *
 * <p>本端口只做「参数归一化 + 委派既有确定性应用服务（FePartnerInfoService /
 * FePartnerAdmissionService）」；不直写业务表、不改状态机、不吞异常。
 * 读操作返回 {@code {items:[...], count:N}} 结构；命令操作返回结构化结果。
 *
 * <p>权限、Schema、风险、HITL、幂等、审计与 Outbox 由 Action Gateway 闸门统一承担，
 * 领域端口只负责在网关之外直调时同样 fail-closed（缺权限/缺幂等键即显式拒绝）。
 */
public interface PartnerActionPort {

    /** 伙伴主档分页列表（QUERY）。 */
    Map<String, Object> listPartners(String keyword, String status, String role, String grade,
                                     String scope, Long ownerId, Long deptId,
                                     String sort, String orderDirection,
                                     Integer pageNum, Integer pageSize);

    /** 伙伴主档详情（QUERY）。 */
    Map<String, Object> getPartnerDetail(Long id);

    /** 伙伴统计卡片（QUERY）：total/qualified/pending/expiring/amount。 */
    Map<String, Object> getPartnerStats(String scope);

    /** 准入申请分页列表（QUERY）。 */
    Map<String, Object> listAdmissions(Long partnerId, String keyword, String status,
                                       String roleType, String source, String scope,
                                       String sort, String orderDirection,
                                       Integer pageNum, Integer pageSize);

    /** 准入审核（COMMAND，L3）：通过→主档 qualified + 角色 active + 写流水；驳回→申请 rejected。 */
    Map<String, Object> reviewAdmission(Long id, Boolean approved, String opinion, String requestKey);

    /** 伙伴状态流转（COMMAND，L3）：状态机 + 原因码 + 角色启停 + 写流水。 */
    Map<String, Object> transitPartnerStatus(Long id, String status, String reason, String reasonCode,
                                             String requestKey);
}
