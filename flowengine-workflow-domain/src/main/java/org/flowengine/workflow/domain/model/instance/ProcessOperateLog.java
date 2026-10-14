package org.flowengine.workflow.domain.model.instance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程操作日志领域模型
 * <p>
 * 字段与 {@code ProcessOperateLogPO} 逐字同名同序（含 logId / operatorName / operateType /
 * operateContent / approvalResult / delFlag 等仅内存持有、非数据库列的兼容字段），
 * 不"顺手改正"非规范拼写。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProcessOperateLog {

    private Long id;

    private String logId;

    private String processInstanceId;

    private String stepInstanceId;

    private String taskId;

    private String operator;

    private String operatorName;

    private String operateType;

    private String operateContent;

    private String action;

    private String comment;

    private String approvalResult;

    private String beforeStatus;

    private String afterStatus;

    private LocalDateTime operateTime;

    private LocalDateTime createTime;

    private String ipAddress;

    private String userAgent;

    private String extraData;

    private String createBy;

    private Integer delFlag;
}
