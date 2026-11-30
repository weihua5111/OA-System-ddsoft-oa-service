package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import org.flowengine.workflow.domain.model.task.TaskAction;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.HashMap;

/**
 * 流程实例领域模型
 */
@Data
@Builder
public class ProcessInstance {

    private String id;
    private String processDefinitionId;
    private String processDefinitionKey;
    private String businessKey;
    private String name;
    private String description;
    private String status;
    private String startUserId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String endActivityId;
    private String cancelReason;
    private String cancelUserId;
    private Map<String, Object> variables;
    private String tenantId;
    
    // 2026-09-04 - 新增字段以支持 InstInfoPO 的完整映射
    private String starter;            // 发起人
    private String urgency;            // 紧急程度
    private String procId;             // 流程定义ID
    private String procKey;            // 流程定义Key
    private String currentStepId;      // 当前步骤ID
    private String currentStepName;    // 当前步骤名称
    private String taskid;             // 当前任务ID
    private String sn;                 // 流水号
    private String businessType;       // 业务类型
    private Integer holdUpStatus;      // 挂起状态
    private Integer timeOutStatus;     // 超时状态
    private Integer deleteStatus;      // 删除状态
    private String workNameExpression; // 工作名称表达式
    private String stepFormInfo;       // 步骤表单信息
    private String formId;             // 表单ID
    private String frmVer;             // 表单版本
    private LocalDateTime startime;    // 发起时间
    private LocalDateTime updateTime;   // 更新时间

    public static final String STATUS_RUNNING = "RUNNING";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_SUSPENDED = "SUSPENDED";
    public static final String STATUS_TERMINATED = "TERMINATED";

    public boolean isRunning() {
        return STATUS_RUNNING.equals(status);
    }

    public boolean isCompleted() {
        return STATUS_COMPLETED.equals(status) || STATUS_CANCELLED.equals(status);
    }

    public void cancel(String reason, String userId) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例已完成，无法取消");
        }
        this.status = STATUS_CANCELLED;
        this.endTime = LocalDateTime.now();
        this.cancelReason = reason;
        this.cancelUserId = userId;
    }

    public void executeTask(String taskId, TaskAction action) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例未在运行，无法执行任务");
        }
        if (variables == null) {
            variables = new HashMap<>();
        }
        variables.putAll(action.getVariables());
    }

    public void validateTaskAction(String taskId, TaskAction action) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例未在运行");
        }
    }

    public void delegate(String targetUserId, String userId) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例未在运行");
        }
    }

    public void transfer(String targetUserId, String userId) {
        if (!isRunning()) {
            throw new IllegalStateException("流程实例未在运行");
        }
    }

    /**
     * 挂起冻结：独立列 hold_up_status，不改业务阶段 status。
     *
     * <p>20261130-chenweihua：库里 1=申请中/2=办理中/3=已完成/4=已取消/9=已终止，
     * 没有「SUSPENDED」对应的状态码。旧实现写 status="SUSPENDED" 会在落库映射时抛异常，
     * 生产链路已改为直接写 hold_up_status；这里把领域语义一并纠正，避免误用。
     */
    public void holdUp() {
        this.holdUpStatus = 1;
        this.updateTime = LocalDateTime.now();
    }

    /** 解冻：只清 hold_up_status，不动业务阶段 status。20261130-chenweihua */
    public void unholdUp() {
        this.holdUpStatus = 0;
        this.updateTime = LocalDateTime.now();
    }

    /** 20261130-chenweihua：是否处于冻结状态 */
    public boolean isHeldUp() {
        return this.holdUpStatus != null && this.holdUpStatus == 1;
    }

    /** 终止后重启：业务阶段回到进行中并解冻。20261130-chenweihua */
    public void restart() {
        this.status = STATUS_RUNNING;
        this.endTime = null;
        this.holdUpStatus = 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * @deprecated 20261130-chenweihua：挂起走独立的 hold_up_status，
     * 改用 {@link #holdUp()}；本方法旧实现写 status="SUSPENDED" 会落库失败。
     */
    @Deprecated
    public void suspend() {
        holdUp();
    }

    /**
     * @deprecated 20261130-chenweihua：解冻只清 hold_up_status，改用 {@link #unholdUp()}；
     * 终止后重启请用 {@link #restart()}，原来靠本方法把 status 改回 RUNNING 的语义已拆出。
     */
    @Deprecated
    public void activate() {
        unholdUp();
    }
}
