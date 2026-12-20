package org.flowengine.meeting.application.vo;

import lombok.Data;

/**
 * 出参契约，字段名即前端驼峰契约。
 */
@Data
public class MaterialVO {

    private Long id;
    private Long meetingId;
    private String name;
    private String category;
    private String role;
    private String uploader;
    private Long size;
    private String uploadedAt;
    private String url;
    private String fileType;
}
