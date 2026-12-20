package org.flowengine.asset.application.dto;

public record LocationSaveDTO(String id, String locationCode, String locationName, String parentId,
                              String locationType, String address, String managerUserId, Integer capacity,
                              String isVirtual, Integer sortOrder, String remark, Integer revision) {
}
