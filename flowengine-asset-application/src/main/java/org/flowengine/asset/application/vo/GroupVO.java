package org.flowengine.asset.application.vo;

import lombok.Data;

@Data
public class GroupVO {
    private String id;
    private String groupNo;
    private String groupName;
    private String groupType;
    private Integer assetCount;
    private String status;
    private Integer revision;
}
