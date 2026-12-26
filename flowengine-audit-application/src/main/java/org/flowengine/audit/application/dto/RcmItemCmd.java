package org.flowengine.audit.application.dto;

/**
 * RCM 明细行新增/修改入参（id 为空为新增，否则为修改）。
 * 控制相关字段（控制名称/目标/频率/关键控制/承载系统）以控制库当前档案为准，不采信入参。
 */
public record RcmItemCmd(
        String id,
        String rcmId,
        String riskId,
        String controlId,
        String testProcedure,
        String testMethod,
        String ownerDept,
        String ownerPost,
        Integer walkthroughRequired,
        Integer sort
) {
}