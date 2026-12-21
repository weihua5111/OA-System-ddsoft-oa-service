package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 机房图纸出参；ID 为字符串，revision 供前端保存时做乐观锁。 */
@Data
public class DcimFloorplanVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String drawingName;
    private String siteName;
    private String docJson;
}
