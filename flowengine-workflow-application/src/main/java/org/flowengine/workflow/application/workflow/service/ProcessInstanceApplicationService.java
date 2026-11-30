package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 流程实例应用服务（Facade 模式）
 * 作为统一入口，委托给各个专门的服务类处理具体业务
 * 
 * 重构时间：2026-09-05
 * 重构说明：将原有 4703 行代码拆分为多个专门服务类，本类作为 Facade 保持原有接口不变
 * 
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceApplicationService {

    // 基础服务
    private final ProcessInstanceBasicService basicService;
    private final ProcessInstanceQueryService queryService;
    private final ProcessInstanceLifecycleService lifecycleService;
    private final ProcessInstanceFavoriteService favoriteService;
    private final ProcessInstanceDraftService draftService;
    private final ProcessInstanceDisplayService displayService;
    private final ProcessInstanceConfigService configService;
    /** 彻底删除（物理清理）走独立服务，避免主服务里堆 17 张表的级联删除 */
    private final ProcessInstancePurgeService purgeService;

    // 读侧归属校验。此前本方法只按 instId 查实例，
    // 任何登录用户遍历 instId 即可读取全租户审批实例详情，与写侧 16 处
    // assertInstanceManageAdmin() 的保护强度完全不对等。
    private final ProcessInstanceAccessGuard accessGuard;

    // ==================== 基础 CRUD 操作（委托给基础服务） ====================

    /**
     * 分页查询流程实例
     */
    public List<InstInfoVO> queryPage(ProcessInstanceQueryDTO query) {
        return queryService.queryPage(query);
    }

    /**
     * 统计流程实例总数
     */
    public long countByQuery(ProcessInstanceQueryDTO query) {
        return queryService.countByQuery(query);
    }

    /**
     * 根据实例ID查询
     *
     * <p>：读侧归属校验。此前本方法只按 instId 查实例，
     * 任何登录用户遍历 instId 即可读取全租户审批实例详情，与写侧 16 处
     * assertInstanceManageAdmin() 的保护强度完全不对等。
     *
     * <p><b> 修正：判权在前，取数在后。</b>原先实现是
     * 「先 getByIdAsVO 再 assertReadableWithSession」，并注释称顺序不能反——
     * 那条论证方向写反了，描述的其实是当前顺序自身的缺陷：先查实例时，
     * 不存在的 instId 抛 instanceNotFound（404）、存在但非参与人抛
     * instanceAccessDenied（403），两种响应可区分，普通账号据此即可枚举
     * 全租户哪些审批实例在流转。
     *
     * <p>判权前置后两条路径都落到 assertReadableWithSession：
     * 不存在的 instId 查不到参与人 → 非参与人分支 → instanceAccessDenied；
     * 存在的非参与人实例同样走该分支。两者响应完全一致，预言机消失。
     * assertReadableWithSession 自行查询参与人、不依赖实例 VO，故可安全前置。
     * 代价是用户访问一个已被删除的流程会看到「无权访问」而非「不存在」，
     * 这是 RFC 9110 §15.5.4 允许的 404/403 合并方向，用可诊断性换不可枚举性。</p>
     */
    public InstInfoVO getByInstId(String instId) {
        accessGuard.assertReadableWithSession(instId);
        InstInfoVO vo = basicService.getByIdAsVO(instId);
        // 20261130-chenweihua：软删除实例仍留在业务表供监控恢复，普通入口必须挡住；
        // 放在判权之后，避免用错误差异枚举哪些 instId 存在
        if (vo != null && vo.getDeleteStatus() != null && vo.getDeleteStatus() == 1) {
            throw WorkflowBusinessException.instanceDeleted(instId);
        }
        return vo;
    }

    // ==================== 生命周期管理（委托给生命周期服务） ====================

    /**
     * 启动流程实例
     */
    public ProcessInstanceVO start(ProcessInstanceCreateDTO dto, String userId) {
        return lifecycleService.start(dto, userId);
    }

    /**
     * 挂起流程实例
     */
    public void suspend(String instId, String userId) {
        lifecycleService.suspend(instId, userId);
    }

    /**
     * 激活流程实例
     */
    public void activate(String instId, String userId) {
        lifecycleService.activate(instId, userId);
    }

    /**
     * 删除流程实例（逻辑删除）
     */
    public void delete(String instId, String userId) {
        // 20261130-chenweihua：原实现走 basicService.delete 只把 status 改成 CANCELLED(4)，
        // delete_status 仍为 0，监控页既不显示「已删除」也无法走恢复流程；统一改为逻辑删除
        deleteProcessInst(instId, "监控删除", userId);
    }

    /**
     * 取消流程实例
     */
    public void cancel(String instId, String reason, String userId) {
        lifecycleService.cancel(instId, reason, userId);
    }

    /**
     * 终止流程实例
     */
    public void terminate(String instId, String stepId) {
        lifecycleService.terminate(instId, stepId);
    }

    /**
     * 恢复流程实例
     */
    public void restore(String instId) {
        // 20261130-chenweihua：监控页「恢复」针对 delete_status=1 的实例，
        // 原实现调 restart 只认 status=9，删除态恢复必然失败；改走删除态恢复
        restoreProcessInst(instId, null);
    }

    // ==================== 查询相关（委托给查询服务） ====================

    /**
     * 监控列表查询
     */
    public Map<String, Object> queryMonitorPage(String cateId, String name, String sn, 
                                               String status, String fromdate, String todate, 
                                               Integer pageNum, Integer pageSize) {
        return queryService.queryMonitorPage(cateId, name, sn, status, fromdate, todate, pageNum, pageSize);
    }

    /**
     * 获取实例选择器数据
     */
    public List<ProcessInstanceSelectorVO> getSelectorDataInstList(ProcessInstanceSelectorDTO dto) {
        return queryService.getSelectorDataInstList(dto);
    }

    /**
     * 获取我的相关实例列表
     * 
     * @param userId 用户ID
     * @param keyword 关键字搜索
     * @param relateType 关联类型
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 相关实例列表
     */
    public List<MyRelatedInstanceVO> getMyRelateInstList(String userId, String keyword,
                                                          String relateType, int pageNum, int pageSize) {
        return queryService.getMyRelateInstList(userId, keyword, relateType, pageNum, pageSize);
    }

    // ==================== 收藏管理（委托给收藏服务） ====================

    /**
     * 收藏流程
     */
    public void favorite(String instId) {
        favoriteService.favorite(instId);
    }

    /**
     * 取消收藏
     */
    public void cancelFavorite(String instId) {
        favoriteService.cancelFavorite(instId);
    }

    // ==================== 草稿管理（委托给草稿服务） ====================

    /**
     * 保存草稿回调
     */
    public SaveDraftResultVO saveDraftCallback(SaveDraftCallbackDTO dto) {
        return draftService.saveDraftCallback(dto);
    }

    /**
     * 获取草稿数据
     */
    public Map<String, Object> getDraftData(String instId) {
        return draftService.getDraftData(instId);
    }

    // ==================== 展示相关（委托给展示服务） ====================

    /**
     * 获取流程时间线
     */
    public List<Map<String, Object>> getTimeline(String instId) {
        return displayService.getTimeline(instId);
    }

    /**
     * 获取流程进度SVG
     */
    public String getTrace(String instId) {
        return displayService.getTrace(instId);
    }

    /**
     * 获取紧急程度
     */
    public String getUrgency(String instId) {
        return displayService.getUrgency(instId);
    }

    /**
     * 更新紧急程度
     */
    public void updateUrgency(String instId, String urgency) {
        displayService.updateUrgency(instId, urgency);
    }

    /**
     * 更新工作名称
     */
    public void updateWorkName(String instId, String workName) {
        displayService.updateWorkName(instId, workName);
    }

    /**
     * 获取关联标题
     */
    public String getTitle(String stepId, String procId, String instId) {
        return displayService.getTitle(stepId, procId, instId);
    }

    /**
     * 获取关联流程列表
     */
    public List<InstInfoVO> getRelatedInstList(String instId) {
        return displayService.getRelatedInstList(instId);
    }

    // ==================== 保留的原有方法（待迁移） ====================

    /**
     * 获取流程概况
     */
    public Map<String, Object> getProfile(String procId, String instId, String stepId, String taskId) {
        return configService.getProfile(procId, instId, stepId, taskId);
    }

    /**
     * 获取流程详情
     */
    public ProcessInstanceProfileVO getProfileDetail(String procId, String instId, String stepId, String taskId, String activeStepId) {
        return configService.getProfileDetail(procId, instId, stepId, taskId, activeStepId);
    }

    /**
     * 获取流程发起表单配置
     */
    public String getStartForm(String procKey) {
        return configService.getStartForm(procKey);
    }

    /**
     * 获取流程定义详情
     */
    public InstInfoVO getProcessDefinition(String procKey) {
        return configService.getProcessDefinition(procKey);
    }

    /**
     * 保存表单数据
     */
    public void saveFormData(String instId, Map<String, Object> formData) {
        configService.saveFormData(instId, formData);
    }

    /**
     * 获取 Flowable 引擎网关（供内部使用）
     *
     * <p> 第 6 批：返回类型由 infrastructure 的 {@code FlowableEngineService}
     * 收敛为 domain 端口 {@link org.flowengine.workflow.domain.gateway.FlowableEngineGateway}，
     * 避免 application/api 层经由本方法间接依赖 infrastructure。
     *
     * @return Flowable 引擎网关（domain 端口）
     */
    public org.flowengine.workflow.domain.gateway.FlowableEngineGateway getFlowableEngineGateway() {
        return lifecycleService.getFlowableEngineGateway();
    }

    /**
     * 彻底删除流程实例
     */
    public void deleteLogic(String instId) {
        lifecycleService.deleteLogic(instId);
    }

    /**
     * 删除流程实例（逻辑删除）
     */
    public void deleteProcessInst(String instId, String reason, String operatorId) {
        lifecycleService.deleteProcessInst(instId, reason, operatorId);
    }

    /**
     * 彻底删除流程实例（物理删除，不可恢复）。
     *
     * <p>原 /thorough-delete 端点调的是 {@link #deleteProcessInst}（逻辑删除，只置
     * delete_status=1 并删引擎实例），业务表行还在、列表也没过滤该标记，
     * 用户看到的就是「彻底删除没效果」。现在改走 {@link ProcessInstancePurgeService}：
     * 删引擎 + 逐张清理实例关联表 + 物理删主表，删完在监控/审批/工作台都查不到，
     * 从消息通知等外部链接进入详情页会提示流程已删除。
     */
    public void thoroughDeleteProcessInst(String instId, String operatorId) {
        purgeService.purgeInstance(instId, operatorId);
    }

    /**
     * 恢复流程实例
     */
    public void restoreProcessInst(String instId, String operatorId) {
        lifecycleService.restoreProcessInst(instId, operatorId);
    }

    /**
     * 停止流程实例
     */
    public void stopProcessInst(String instId, String stepId, String reason, String operatorId) {
        lifecycleService.stopProcessInst(instId, stepId, reason, operatorId);
    }

    /**
     * 恢复已终止的流程实例
     */
    public void restartProcessInst(String instId) {
        lifecycleService.restart(instId);
    }
}
