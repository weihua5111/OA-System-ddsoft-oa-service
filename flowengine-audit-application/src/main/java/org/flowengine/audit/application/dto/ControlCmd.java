package org.flowengine.audit.application.dto;

/**
 * 控制库新增/修改入参。
 */
public record ControlCmd(
        String code,
        String name,
        String objective,
        String description,
        String controlType,
        String controlMode,
        String frequency,
        String ownerId,
        String ownerName,
        String orgName,
        String systemName,
        Integer isKey,
        String designEffectiveness,
        String operatingEffectiveness,
        String remark
) {
}