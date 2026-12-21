package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 四级空间节点 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimSpaceNodeVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String nodeName;
    private String nodeType;
    private String parentId;
    private String rackId;
    private String remark;
}
