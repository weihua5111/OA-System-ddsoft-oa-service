package org.flowengine.asset.application.vo;

import lombok.Data;

import java.util.List;

@Data
public class LocationVO {
    private String id;
    private String locationCode;
    private String locationName;
    private String parentId;
    private Integer level;
    private String isLeaf;
    private String locationType;
    private String locationPath;
    private String address;
    private String managerUserId;
    private Integer capacity;
    private String isVirtual;
    private Integer sortOrder;
    private String status;
    private Integer revision;
    private List<LocationVO> children;
}
