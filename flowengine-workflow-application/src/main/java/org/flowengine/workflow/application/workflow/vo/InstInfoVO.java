package org.flowengine.workflow.application.workflow.vo;

import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程实例视图对象 - 对应 InstInfoPO
 * 用于Controller层返回值，禁止在Controller中直接引用PO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class InstInfoVO {

    private Long id;
    private String instId;
    private String name;
    private String sn;
    private LocalDateTime startime;
    private String starter;
    /**
     * 20260711-新增：申请人用户ID（通过 starter 关联 sys_user 查询得到）
     */
    private Long userId;
    /**
     * 20260711-新增：申请人姓名（通过 starter 关联 sys_user.nick_name）
     * 注意：不要使用 inst.name（流程名）作为申请人姓名
     */
    private String userName;
    /**
     * 20260711-新增：申请人部门名称
     */
    private String deptName;
    /**
     * 20260711-新增：当前步骤办理人（多人用逗号分隔），从 fe_wf_inst_step.curhandler 关联查询
     * 标识当前待办人 / 待审人。流程未流转时为空
     */
    private String curhandler;
    private String urgency;
    private String num;
    private String workNameExpression;
    private String stepFormInfo;
    private String processName;
    private Integer status;
    private Integer holdUpStatus;
    private Integer timeOutStatus;
    private Integer deleteStatus;
    private String excelTotalAddress;
    private String excelMonthAddress;
    private String procId;
    private String procKey;
    private String modelid;
    private String currentStepId;
    private String currentStepName;
    private String taskid;
    private String stepid;
    private String businessKey;
    private String businessType;
    private String formId;
    private String frmVer;
    private Long tenantId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer delFlag;

    public LocalDateTime getStartTime() {
        return this.startime;
    }

    public String getProcName() {
        return this.name != null ? this.name : this.processName;
    }

    public String getStepName() {
        return this.currentStepName;
    }

    public String getTitle() {
        return this.name;
    }
}
