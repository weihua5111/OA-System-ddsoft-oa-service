package org.flowengine.workflow.domain.model.instance;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 流程实例信息领域模型（对应 fe_wf_inst_info 表只读子集）
 * <p>
 * 仅包含分类统计场景所需的字段，后续阶段扩展实例管理时再补全。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InstInfo {

    /** 主键 */
    private Long id;

    /** 实例 ID */
    private String instId;

    /** 流程名称 */
    private String name;

    /** 流水号 */
    private String sn;

    /** 发起人 */
    private String starter;

    /** 实例状态: 1-申请, 2-执行中, 3-已办结 */
    private Integer status;

    /** 删除状态: 0-未删除, 1-已删除 */
    private Integer deleteStatus;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 流程定义 ID */
    private String procId;

    /** 流程键 */
    private String procKey;

    /** 模型ID（fe_wf_model.id，对应 step_setting.model_id） */
    private String modelid;

    /** 当前步骤ID */
    private String currentStepId;

    /** 当前步骤名称 */
    private String currentStepName;

    /** 创建时间 */
    private LocalDateTime createTime;

    // ==================== 业务字段（2026-09-05 扩展） ====================
    // 开发时间：2026-09-05
    // 作者：chenweihua
    // 说明：为支持应用层业务查询，扩展以下业务字段
    // 这些字段对应 fe_wf_inst_info 表中的业务字段，用于流程实例的业务属性管理

    /** 紧急程度：普通/紧急/非常紧急 */
    private String urgency;

    /**
     * 紧急程度中文名（fe_wf_inst_info.urgency_name）。
     *
     * <p>20261016-chenweihua：与 urgency 成对存在。写侧统一落「编码 + 中文名」，
     * 读侧优先用中文名、为空才回退编码推导——避免全仓 5 份口径不一的 switch 影响展示。</p>
     */
    private String urgencyName;

    /** 业务类型：标识流程实例所属的业务分类 */
    private String businessType;

    /** 业务键：关联业务系统的唯一标识 */
    private String businessKey;

    /** 表单ID：流程实例关联的表单标识 */
    private String formId;

    /** 表单版本：流程实例关联的表单版本号 */
    private String frmVer;

    /** 任务ID：流程实例关联的任务标识 */
    private String taskid;

    // ==================== ADR-0010 快照字段 ====================

    /**
     * 启动时引用的流程配置版本号（fe_wf_inst_info.proc_version）。
     *
     * <p>20261016-chenweihua：此前本领域模型漏了这个字段，导致 PO → 领域的转换把它丢掉，
     * 详情页只能从 {@code proc_id} 字符串里解析版本号，没有第二个来源可供交叉校验
     * （实测库里存在 {@code proc_id=...:8:...} 但 {@code proc_version=2} 的矛盾行）。
     * 补上后，{@code ProcessInstanceConfigService} 可以比对两者，不一致时报错而不是猜。</p>
     *
     * <p><b>权威性说明</b>：{@code proc_id} 是 Flowable 的流程定义 ID，
     * 与 {@code act_re_procdef.version_} 同步，是第一权威；本字段是发起时的业务版本号快照，
     * 两者不一致时以 {@code proc_id} 为准，但必须暴露出来让调用方能发现数据被污染。</p>
     */
    private Integer procVersion;

    /** 启动时引用的 fe_wf_process_definition.id */
    private Long procDefinitionDbId;

    /** 启动那一刻 step_settings 的 JSON 快照 */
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

    /** 启动时的 BPMN XML 快照 */
    private String bpmnXmlSnapshot;

    /** 本实例启动时的快照 SHA-256 */
    private String snapshotHash;

    // ==================== 20261013-A0-2 新增 ====================
    // 全局搜索的"实例"结果项要展示发起时间(start_time)与更新时间(update_time)，
    // 原 GlobalSearchApplicationService 直接读 InstInfoPO 拿这两个值；
    // 改成走领域端口后 PO 不再出 infrastructure，故在此补上这两个只读字段，
    // 否则搜索结果的 createTime/updateTime 会退化成空串（行为漂移）。

    /** 发起时间（fe_wf_inst_info.start_time） */
    private LocalDateTime startime;

    /** 更新时间（fe_wf_inst_info.update_time） */
    private LocalDateTime updateTime;

    // ==================== 20261014-A0-2 第 6 批新增 ====================
    // 背景：DocumentProcessingService / FreeFlowApplicationService / ProcessInstanceDraftService /
    // ProcessInstanceQueryService / SubscriptionApplicationService 五个 application service
    // 从直连 InstInfoMapper 改为走 InstInfoRepository 端口后，PO 不再出 infrastructure，
    // 以下字段按需从 InstInfoPO 逐字（含拼写）补齐到领域模型，保证行为等价：
    // - processName：fe_wf_inst_info.process_name 列（PO 字段名拼写同左）
    // - num：实例编号（NOT NULL 列，插入必须赋值）
    // - holdUpStatus / timeOutStatus：挂起/超时状态（草稿创建与监控列表需要）

    /** 流程名称（fe_wf_inst_info.process_name） */
    private String processName;

    /** 编号（fe_wf_inst_info.num，NOT NULL） */
    private String num;

    /** 挂起状态: 0-未挂起, 1-已挂起 */
    private Integer holdUpStatus;

    /** 超时状态: 0-未超时, 1-已超时 */
    private Integer timeOutStatus;

    // 20261014-A0-2 第 6 批补充（ProcessInstanceQueryService 迁移需要）：
    // InstInfoVO 的字段集与旧 PO→VO 映射逐字对齐，以下字段名与 PO 拼写一致，
    // 保证 queryPage/监控列表返回前端的 VO 行为不变。

    /** 工作名称表达式 */
    private String workNameExpression;

    /** 步骤表单信息 */
    private String stepFormInfo;

    /** Excel总表地址 */
    private String excelTotalAddress;

    /** Excel月份表地址 */
    private String excelMonthAddress;

    /** 步骤ID（PO 中为非持久化别名字段，表中无此列；与 PO 拼写一致） */
    private String stepid;

    /** 租户ID */
    private Long tenantId;
}
