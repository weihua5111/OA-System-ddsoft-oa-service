package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程实例持久化对象 - 对应 oa_instinfo 表
 */
@Data
@TableName("fe_wf_inst_info")
public class InstInfoPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 实例ID */
    private String instId;

    /** 流程名称 */
    private String name;

    /**
     * 流程名称（fe_wf_inst_info.process_name）。
     * <p>
     * 20260723-新增：业务上「流程名称」通常用 process_name 列，name 列历史上只是为了兼容
     * 老接口的"流程标题"用了 process_name 的别名。某些查询/导出/详情页只读 process_name，
     * 老历史数据没写 process_name 时它会显示空——这里新发起流程同步双写两列，旧历史数据
     * 暂不迁移（前端已做兜底）。
     */
    @com.baomidou.mybatisplus.annotation.TableField("process_name")
    private String processName;

    /** 流水号 */
    private String sn;

    /** 发起时间 */
    @com.baomidou.mybatisplus.annotation.TableField("start_time")
    private LocalDateTime startime;

    /** 发起人 */
    private String starter;

    /**
     * 发起人姓名 —— 业务层主动 set 注入，不持久化到 fe_wf_inst_info 表（表无该列）。
     * <p>
     * 用途：流程详情/历史记录/退回记录展示发起人姓名时无需再查 sys_user 表。
     * PO 不直接依赖 SysUserMapper，避免循环依赖；调用方注入即可。
     * </p>
     */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String starterName;

    /** 紧急程度 */
    private String urgency;

    /**
     * 紧急程度中文名（fe_wf_inst_info.urgency_name）。
     *
     * <p>20261016-chenweihua：此列在库里一直存在且历史数据有值，但 PO 从未映射它，
     * 详情页只能拿 {@code urgency} 编码在代码里现推（{@code resolveUrgencyName}），
     * 而那个 switch 在全仓有 5 份、口径还不一致。映射上来后，详情页直接读这一列，
     * 只有列为空时才回退推导。</p>
     */
    @com.baomidou.mybatisplus.annotation.TableField("urgency_name")
    private String urgencyName;

    /** 编号 */
    private String num;

    /** 工作名称表达式 */
    private String workNameExpression;

    /** 步骤表单信息 */
    private String stepFormInfo;

    /** 流程启动时的 BPMN XML 快照 - 用于"已启动实例"不受改图影响 */
    private String bpmnXmlSnapshot;

    /** 实例状态: 1-申请, 2-执行中, 3-已办结 */
    private Integer status;

    /** 挂起状态: 0-未挂起, 1-已挂起 */
    private Integer holdUpStatus;

    /** 超时状态: 0-未超时, 1-已超时 */
    private Integer timeOutStatus;

    /** 删除状态: 0-未删除, 1-已删除 */
    private Integer deleteStatus;

    /** Excel总表地址 */
    private String excelTotalAddress;

    /** Excel月份表地址 */
    private String excelMonthAddress;

    /** 流程定义ID */
    private String procId;

    /** 流程键 */
    private String procKey;

    /** 模型ID（fe_wf_model.id，对应 step_setting.model_id） */
    @com.baomidou.mybatisplus.annotation.TableField("modelid")
    private String modelid;

    /** 当前步骤ID */
    private String currentStepId;

    /** 当前步骤名称 */
    private String currentStepName;

    /** 当前任务ID */
    private String taskid;

    /** 步骤ID - fe_wf_inst_info 表中无此列，标记为非持久化字段 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String stepid;

    /** 业务主键 */
    private String businessKey;

    /** 业务类型 */
    private String businessType;

    /** 表单ID */
    private String formId;

    /** 表单版本 */
    private String frmVer;

    /** 租户ID */
    private Long tenantId;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    // ==================== 20260724 新增字段（ADR-0010 流程定义版本化快照）====================

    /** 启动时引用的流程版本号（从 proc_def_id 解析或 version 表查） */
    private Integer procVersion;

    /** 启动时引用的 fe_wf_process_definition.id */
    private Long procDefinitionDbId;

    /** 启动那一刻 step_settings 的 JSON 快照（双保险 1） */
    private String snapshotStepSettings;

    /** 启动那一刻 form_config 的 JSON 快照 */
    private String snapshotFormConfig;

    /** 启动那一刻 button_config 的 JSON 快照 */
    private String snapshotButtonConfig;

    /** 启动那一刻 人员规则的 JSON 快照 */
    private String snapshotParticipantRules;

    /** 启动那一刻 定时规则的 JSON 快照 */
    private String snapshotTimingRules;

    /** 启动那一刻 引导配置的 JSON 快照 */
    private String snapshotGuideConfig;

    /** 本实例启动时的快照 SHA-256（用于审计追溯） */
    private String snapshotHash;

    // ==================== 兼容oa-jees…系统的getter方法 ====================

    /** 兼容oa-jees…系统 getStartTime() */
    public LocalDateTime getStartTime() {
        return this.startime;
    }

    /** 兼容oa-jees…系统 setStartTime() */
    public void setStartTime(LocalDateTime startTime) {
        this.startime = startTime;
    }

    /** 兼容oa-jees…系统 getProcName() */
    public String getProcName() {
        return this.name != null ? this.name : this.processName;
    }

    /** 兼容oa-jees…系统 getStepName() */
    public String getStepName() {
        return this.currentStepName;
    }

    /** 兼容oa-jees…系统 getTitle() */
    public String getTitle() {
        return this.name;
    }

    /**
     * 删除状态 setter 必须用包装类型 Integer。
     * 为什么：@Data 只要检测到同名方法就不再生成 setDeleteStatus(Integer)，这里若写成 int，
     * 调用方传 null（新建实例尚未赋值时）会走自动拆箱 Integer.intValue() 直接抛 NPE，
     * 整个发起流程接口返回 500。同理 status 也必须用 Integer。
     */
    public void setDeleteStatus(Integer deleteStatus) {
        this.deleteStatus = deleteStatus;
    }

    /** Getter alias for starter (used by services) */
    public String getStarter() {
        return this.starter;
    }

    /**
     * Getter for starterName —— 返回发起人姓名。
     * <p>
     * 实现优先级（fallback 链）：
     * ①若外部已 setStarterName() 设过值 → 直接返回（最常用，用于业务层主动注入）；
     * ②否则返回 null（PO 不依赖 SysUserMapper，避免循环依赖）。
     * </p>
     * <p>
     * <b>调用方契约</b>：业务层在拿到 InstInfoPO 后，如果需要发起人姓名展示，
     * 应主动调用 {@link #setStarterName(String)} 注入（通常由 SysUserMapper 查询后赋值）。
     * </p>
     *
     * @return 发起人姓名；未设置返回 null（PO 不会自动查 DB）
     */
    public String getStarterName() {
        return this.starterName;
    }

    /**
     * 主动设置发起人姓名（业务层使用，避免 PO 依赖 SysUserMapper 引起循环依赖）。
     */
    public void setStarterName(String starterName) {
        this.starterName = starterName;
    }

    public Long getId() {
        return id;
    }

    public String getInstId() {
        return instId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSn() {
        return sn;
    }

    public LocalDateTime getStartime() {
        return startime;
    }

    public String getUrgency() {
        return urgency;
    }

    public Integer getStatus() {
        return status;
    }

    /** 同 setDeleteStatus：状态映射返回值可能为 null，用 Integer 避免自动拆箱 NPE */
    public void setStatus(Integer status) {
        this.status = status;
    }

    public Integer getDeleteStatus() {
        return deleteStatus;
    }

    public String getCurrentStepId() {
        return currentStepId;
    }

    public String getCurrentStepName() {
        return currentStepName;
    }

    public String getProcKey() {
        return procKey;
    }

    public String getProcId() {
        return procId;
    }

    public String getBusinessKey() {
        return businessKey;
    }

    public String getBusinessType() {
        return businessType;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}
