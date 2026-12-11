package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.repository.AttachmentRepository;
import org.flowengine.workflow.domain.repository.ForwardRecordRepository;
import org.flowengine.workflow.domain.repository.HistoricTaskRepository;
import org.flowengine.workflow.domain.repository.InstBackRepository;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstHoldUpRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstRelatedDataRepository;
import org.flowengine.workflow.domain.repository.InstinfoUeditorStampRepository;
import org.flowengine.workflow.domain.repository.ProcOpinionRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeNotifyRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeRepository;
import org.flowengine.workflow.domain.repository.WfUrgeRecordRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 单个流程实例的「彻底删除」（物理清理）。
 *
 * <p><b>：为什么单独建这个服务</b>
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
 * <p><b>：清理清单只保留库里真实存在的表</b>
 * 原清单里的 {@code fe_workflow_related_data} 与 {@code fe_workflow_stamp_usage} 两张表
 * <b>从来没有被建过</b>（所有建表脚本里都搜不到，库里也不存在）：它们是「关联数据」「盖章位置」
 * 两套历史命名留下的空壳 Mapper，真实数据分别落在 {@code fe_wf_inst_related_data} 与
 * {@code fe_wf_instinfo_ueditor_stamp}。
 * 照着幽灵表名发 DELETE 会得到 {@code relation "..." does not exist}，在 MyBatis 里表现为
 * {@code BadSqlGrammarException} → {@code DataAccessException} → 全局处理返回 500「数据访问异常，请稍后重试」；
 * 又因为整个方法在一个事务里，前面已经删掉的行全部回滚 —— 用户看到的是「既没删掉、还报错」。
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstancePurgeService {

    // 20261130-chenweihua：物理删除单独走引擎网关终止实例，不再复用软删除方法
    private final FlowableEngineGateway flowableEngineGateway;

    private final InstInfoRepository instInfoRepository;
    private final StepInstanceRepository stepInstanceRepository;
    private final StepSignUserRepository stepSignUserRepository;
    private final TempSignUserRepository tempSignUserRepository;
    private final InstCcRepository instCcRepository;
    private final ProcOpinionRepository procOpinionRepository;
    private final AttachmentRepository attachmentRepository;
    private final ForwardRecordRepository forwardRecordRepository;
    private final HistoricTaskRepository historicTaskRepository;
    private final WfSubscribeRepository wfSubscribeRepository;
    private final WfSubscribeNotifyRepository wfSubscribeNotifyRepository;
    /** 关联数据：真实表 fe_wf_inst_related_data（按 inst_id 定位） */
    private final InstRelatedDataRepository instRelatedDataRepository;
    private final InstinfoUeditorStampRepository instinfoUeditorStampRepository;
    private final InstHoldUpRepository instHoldUpRepository;
    private final InstBackRepository instBackRepository;
    private final WfUrgeRecordRepository wfUrgeRecordRepository;

    /**
     * 彻底删除一个流程实例（物理删除，不可恢复）。
     *
     * <p>步骤：
     * <ol>
     *   <li>校验实例存在，并按 businessKey 反查后终止 Flowable 引擎实例；</li>
     *   <li>按 inst_id 清理实例级关联表（抄送/意见/附件/步骤/待办/临时会签/转办/历史任务/
     *       订阅/订阅通知/关联数据/印章位置/挂起/退回/催办）；</li>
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

        // 20261130-chenweihua：不能复用 deleteProcessInst —— 它现在只「软删除 + 引擎挂起」，
        // 物理删除必须真正终止引擎实例，否则业务表删干净了 Flowable 里还在跑。
        var inst = instInfoRepository.findByInstId(instId).orElse(null);
        if (inst == null) {
            throw new WorkflowBusinessException("流程实例不存在 " + instId);
        }
        String procInstId = flowableEngineGateway.findProcInstIdByBusinessKey(instId);
        if (procInstId != null && !procInstId.isBlank()
                && flowableEngineGateway.isInstanceRunningInEngine(procInstId)) {
            flowableEngineGateway.stopProcessInstance(procInstId, "thorough-delete");
            log.info("[彻底删除] 引擎实例已终止: instId={}, procInstId={}", instId, procInstId);
        }

        // 2) 实例级关联表物理清理（顺序：明细表 → 主流程表）
        instCcRepository.deleteByInstId(instId);                    // fe_wf_inst_cc 抄送
        procOpinionRepository.deleteByInstId(instId);               // fe_wf_opinion 意见
        attachmentRepository.deleteByInstId(instId);                // fe_wf_attachment 附件
        stepInstanceRepository.deleteByProcessInstanceId(instId);   // fe_wf_inst_step 步骤实例
        stepSignUserRepository.deleteByInstId(instId);              // fe_wf_step_sign_user 待办/已办
        tempSignUserRepository.deleteByInstId(instId);              // fe_wf_temp_sign_user 临时会签
        forwardRecordRepository.deleteByInstId(instId);             // fe_wf_forward_record 转办记录
        historicTaskRepository.deleteByInstId(instId);              // fe_wf_historic_task 历史任务
        wfSubscribeRepository.deleteByInstId(instId);               // fe_wf_subscribe 订阅
        wfSubscribeNotifyRepository.deleteByInstId(instId);         // fe_wf_subscribe_notify 订阅通知
        instRelatedDataRepository.deleteByInstId(instId);              // fe_wf_inst_related_data 关联数据
        instinfoUeditorStampRepository.deleteByInstId(instId);      // fe_wf_instinfo_ueditor_stamp 印章位置
        instHoldUpRepository.deleteByInstId(instId);                // fe_wf_inst_hold_up 挂起
        instBackRepository.deleteByInstId(instId);                  // fe_wf_inst_back 退回
        wfUrgeRecordRepository.deleteByInstId(instId);              // fe_wf_urge_record 催办
        // 这里不再清「印章使用」。
        // 库里真实存在的是 fe_wf_stamp_usage（fe_workflow_stamp_usage 从未建表），它按
        // 「业务类型 + 业务ID」记录印章被哪个单据引用，没有 inst_id，与实例不是一对一，
        // 按实例删会误伤别的业务；实例级盖章数据已由上面的 fe_wf_instinfo_ueditor_stamp 覆盖。

        // 3) 主表物理删除
        int deleted = instInfoRepository.physicalDeleteByInstId(instId);

        log.info("[彻底删除] 完成: instId={}, fe_wf_inst_info 删除行数={}", instId, deleted);
    }
}
