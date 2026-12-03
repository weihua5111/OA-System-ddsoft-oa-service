package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/**
 * FileReadingRecord（domain 模型）。
 *
 * <p>字段严格对齐 infrastructure 的 FeFileReadingRecordPO，保证直接序列化时 JSON 形状不变。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileReadingRecord {

    public static final String STATUS_START = "1";
    public static final String STATUS_PAUSE = "2";
    public static final String STATUS_COMPLETE = "3";

    private Long id;
    private Long fileId;
    private String fileName;
    private String fileType;
    private String userId;
    private String userName;
    private LocalDateTime readStartTime;
    private LocalDateTime readEndTime;
    private Integer readDuration;
    private String ipAddress;
    private String deviceType;
    private String readStatus;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String tenantCode;
}
