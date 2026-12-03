package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
/**
 * AsyncTask（domain 模型）。
 *
 * <p>字段严格对齐 infrastructure 的 FeAsyncTaskPO，保证直接序列化时 JSON 形状不变。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AsyncTask {

    private Long id;
    private String taskId;
    private String taskType;
    private String taskName;
    private String status;
    private Integer totalCount;
    private Integer processedCount;
    private Integer failedCount;
    private String params;
    private String result;
    private String errorMsg;
    private String createBy;
    private LocalDateTime createTime;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String tenantCode;
    private Integer version;
}
