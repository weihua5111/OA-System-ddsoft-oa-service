package org.flowengine.asset.application.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AttachmentVO {
    private String id;
    private String assetId;
    private String fileId;
    private String fileName;
    private String fileType;
    private Long fileSize;
    private String createBy;
    private LocalDateTime createTime;
}
