package org.flowengine.audit.application.dto;

/** 流程新增/修改入参。 */
public record ProcessCmd(
        String code,
        String name,
        String businessLine,
        String flowChartFile,
        String flowChartUrl,
        String keyNodes,
        String inputDesc,
        String outputDesc,
        String involvedSystems,
        String ownerId,
        String ownerName,
        String status,
        String remark) {
}
