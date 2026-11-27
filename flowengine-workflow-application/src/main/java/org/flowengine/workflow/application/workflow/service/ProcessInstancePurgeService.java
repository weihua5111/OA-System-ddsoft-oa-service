package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.mapper.AttachmentMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ForwardRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.HistoricTaskMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstHoldUpMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstinfoUeditorStampMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcOpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeNotifyMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfUrgeRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowRelatedDataMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowStampUsageMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 单个流程实例的「彻底删除」（物理清理）。
 *
 * <p><b>20261127-chenweihua：为什么单独建这个服务</b>
 * 监控页的「彻底删除」原先走 {@code ProcessInstanceLifecycleService#deleteProcessInst}，
 * 那里只做两件事：删 Flowable 实例 + 把 {@code fe_wf_inst_info.delete_status} 置 1。
 * 业务表行还在、列表查询也没过滤 delete_status，于是用户看到「删了等于没删」。
 *
 * <p>本服务负责真正的物理清理：先复用既有删除逻辑处理引擎侧（含「引擎里已结束」的幂等分支），
 * 再按 inst_id 把实例关联表逐张删干净，最后删 fe_wf_inst_info 主表。
 * 清理范围与 {@code ModelApplicationService} 的「模型彻底删除」保持一致（同一批表、同一顺序），
 * 区别只是范围收敛到单个实例。
 *
 * <p>删除后：待办/已办/我的申请/抄送/监控/工作台都查不到该实例；
 * 从消息通知等外部链接进入详情页时，实例已不存在，前端展示「流程已删除」。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstancePurgeService {

    /** 既有的实例删除能力：负责 Flowable 引擎侧删除与存在性校验 */
    private final ProcessInstanceLifecycleService lifecycleService;

    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final TempSignUserMapper tempSignUserMapper;
    private final InstCCMapper instCCMapper;
    private final ProcOpinionMapper procOpinionMapper;
    private final AttachmentMapper attachmentMapper;
    private final ForwardRecordMapper forwardRecordMapper;
    private final HistoricTaskMapper historicTaskMapper;
    private final WfSubscribeMapper wfSubscribeMapper;
    private final WfSubscribeNotifyMapper wfSubscribeNotifyMapper;
    private final WorkflowRelatedDataMapper workflowRelatedDataMapper;
    private final InstinfoUeditorStampMapper instinfoUeditorStampMapper;
    private final InstHoldUpMapper instHoldUpMapper;
    private final InstBackMapper instBackMapper;
    private final WfUrgeRecordMapper wfUrgeRecordMapper;
    private final WorkflowStampUsageMapper workflowStampUsageMapper;

    /**
     * 彻底删除一个流程实例（物理删除，不可恢复）。
     *
     * <p>步骤：
     * <ol>
     *   <li>复用 {@code deleteProcessInst}：校验实例存在、删 Flowable 实例、置 delete_status=1；</li>
     *   <li>按 inst_id 清理实例级关联表（抄送/意见/附件/步骤/待办/临时会签/转办/历史任务/
     *       订阅/相关数据/印章/挂起/退回/催办/印章使用）；</li>
     *   <li>物理删除 fe_wf_inst_info 主表行。</li>
     * </ol>
     * 全部在一个事务里，任何一步失败都整体回滚，不会留下「一半删一半留」的脏数据。
     *
     * @param instId     流程实例ID
     * @param operatorId 操作人（仅用于日志/引擎删除原因）
     */
    @Transactional(rollbackFor = Exception.class)
    public void purgeInstance(String instId, String operatorId) {
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        log.info("[彻底删除] 开始: instId={}, operatorId={}", instId, operatorId);

        // 1) 引擎侧删除 + delete_status=1（实例不存在时这里会抛「流程实例不存在」）
        lifecycleService.deleteProcessInst(instId, "thorough-delete", operatorId);

        // 2) 实例级关联表物理清理（顺序：明细表 → 主流程表）
        instCCMapper.deleteByInstId(instId);                    // fe_wf_inst_cc 抄送
        procOpinionMapper.deleteByInstId(instId);               // fe_wf_opinion 意见
        attachmentMapper.deleteByInstId(instId);                // fe_wf_attachment 附件
        instStepMapper.deleteByInstId(instId);                  // fe_wf_inst_step 步骤实例
        stepSignUserMapper.deleteByInstId(instId);              // fe_wf_step_sign_user 待办/已办
        tempSignUserMapper.deleteByInstId(instId);              // fe_wf_temp_sign_user 临时会签
        forwardRecordMapper.deleteByInstId(instId);             // fe_wf_forward_record 转办记录
        historicTaskMapper.deleteByInstId(instId);              // fe_wf_historic_task 历史任务
        wfSubscribeMapper.deleteByInstId(instId);               // fe_wf_subscribe 订阅
        wfSubscribeNotifyMapper.deleteByInstId(instId);         // fe_wf_subscribe_notify 订阅通知
        workflowRelatedDataMapper.deleteByInstId(instId);       // fe_workflow_related_data 关联数据
        instinfoUeditorStampMapper.deleteByInstId(instId);      // fe_wf_instinfo_ueditor_stamp 印章
        instHoldUpMapper.deleteByInstId(instId);                // fe_wf_inst_hold_up 挂起
        instBackMapper.deleteByInstId(instId);                  // fe_wf_inst_back 退回
        wfUrgeRecordMapper.deleteByInstId(instId);              // fe_wf_urge_record 催办
        workflowStampUsageMapper.deleteByInstId(instId);        // fe_workflow_stamp_usage 印章使用

        // 3) 主表物理删除
        int deleted = instInfoMapper.physicalDeleteByInstId(instId);

        log.info("[彻底删除] 完成: instId={}, fe_wf_inst_info 删除行数={}", instId, deleted);
    }
}
