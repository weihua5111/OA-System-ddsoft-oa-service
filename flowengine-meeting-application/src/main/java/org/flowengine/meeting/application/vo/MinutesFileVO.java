package org.flowengine.meeting.application.vo;

import lombok.Data;

/**
 * 纪要附件条目出参，字段与前端 MinutesFileVO 逐字对齐（契约 §5.7）。
 */
@Data
public class MinutesFileVO {

    private String id;
    private String name;
    private String url;
    private Long size;
    private String fileType;
    private String uploader;
    private String uploadedAt;
}
