package org.flowengine.asset.application.vo;

import lombok.Data;

@Data
public class ExportTaskVO {
    private String taskId;
    private String status;
    private long estimatedRows;
    private String note;
}
