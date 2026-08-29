package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.MoreFormSaveRequest;
import org.flowengine.workflow.application.workflow.vo.MoreFormVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.MoreFormMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.MoreFormPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 关联表单（MoreForm）应用服务。
 *
 * 对应旧oa-jees...系统 formdesign 模块的 FormDataMoreFormService。
 *
 * === 核心功能 ===
 * 1. 保存关联表单元数据（saveMoreForm）：
 *    - 在 fe_wf_more_form 表中记录"流程实例-业务表单"的关联关系
 *    - 实际业务表单数据存储在业务系统各自的动态表中（不在流程库中）
 *    - 与旧后端 saveMoreFormData() 行为一致：新增关联记录
 *
 * 2. 获取关联表单列表（getMoreFormList / getMoreFormTabs）：
 *    - 按流程实例ID查询关联表单列表（用于 profile.moreForms）
 *    - 按流程定义ID+步骤ID查询关联表单（用于 FormDetail 初始化）
 *
 * === 与旧后端的关键差异 ===
 * 旧后端：实际业务数据存储在动态创建的表中（flow_{flowId}_{formId}_{formVersion}_more），
 *         并通过复杂的 createFormDataTable / saveTableData 等方法管理。
 * 新后端：只记录关联元数据（fe_wf_more_form），业务表单数据由各自业务系统管理。
 *         这符合 RuoYi V5 模块化设计原则。
 *
 * === 前端调用链 ===
 * 1. detail.vue loadProfile() → profile.moreForms 显示关联表单 tab
 * 2. 用户点击关联表单 tab → 打开 FormDetail 抽屉
 * 3. FormDetail 调用 getMoreFormList 获取该步骤的关联表单数据列表
 * 4. 用户编辑表单后点击保存 → 调用 saveMoreForm 保存关联记录
 *
 * @author 2026-07-22 参照旧后端 srjeeping FormDataMoreFormService 实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MoreFormApplicationService {

    /**
     * 关联表单Mapper
     */
    private final MoreFormMapper moreFormMapper;

    /**
     * 系统默认用户ID（用于操作记录）。
     * RuoYi V5 中 userId=1 通常为系统管理员，用于无法获取实际用户ID时的兜底。
     */
    private static final Long SYSTEM_USER_ID = 1L;

    /**
     * 系统默认用户名（用于操作记录）。
     */
    private static final String DEFAULT_USER_NAME = "系统用户";

    // ============================================================
    // 核心方法：保存关联表单（对应旧后端 saveMoreFormData）
    // ============================================================

    /**
     * 保存关联表单。
     *
     * 对应旧后端：FormDataMoreFormService.saveMoreFormData()
     *
     * 行为说明：
     * - 先判断是否已存在相同流程实例+表单ID+版本的关联记录
     * - 如不存在则新增关联记录到 fe_wf_more_form 表
     * - 业务表单数据由前端直接提交到业务系统（不走流程库）
     *
     * @param request 保存请求参数
     * @return 保存结果（含 changeInfo 操作日志）
     */
    @Transactional(rollbackFor = Exception.class)
    public SaveMoreFormResult saveMoreForm(MoreFormSaveRequest request) {
        log.info("[MoreForm] 保存关联表单: flowId={}, instId={}, formId={}, formVersion={}, stepId={}",
                request.getFlowId(), request.getFlowInstId(), request.getFormId(),
                request.getFormVersion(), request.getFlowStepId());

        // 1. 基础校验
        if (!StringUtils.hasText(request.getFlowInstId())) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }
        if (request.getFormId() == null || request.getFormId() <= 0) {
            throw new IllegalArgumentException("业务表单ID无效");
        }

        // 2. 获取当前登录用户
        Long currentUserId = getCurrentUserId();
        String currentUserName = getCurrentUserName();

        // 3. 判断是否已存在关联记录（同一流程实例+同一表单）
        int existingCount = moreFormMapper.countByInstIdAndFormId(
                request.getFlowInstId(),
                request.getFormId(),
                request.getFormVersion() != null ? request.getFormVersion() : 1
        );

        if (existingCount > 0) {
            // 已存在关联，更新时仅记录操作日志（此处不做硬删除，符合幂等性）
            log.info("[MoreForm] 关联记录已存在，跳过新增: instId={}, formId={}",
                    request.getFlowInstId(), request.getFormId());
            return new SaveMoreFormResult(null, buildChangeInfo(request.getFormName(), currentUserName, false));
        }

        // 4. 新增关联记录
        MoreFormPO po = new MoreFormPO();
        po.setInstId(request.getFlowInstId());
        po.setProcId(request.getFlowId());
        po.setStepId(request.getFlowStepId());
        po.setFormId(request.getFormId());
        po.setFormVersion(request.getFormVersion() != null ? request.getFormVersion() : 1);
        po.setFormName(request.getFormName());
        po.setCreateUserId(currentUserId);
        po.setCreateUserName(currentUserName);
        po.setCreateTime(LocalDateTime.now());
        // updateTime 在新增时为 null，由后续更新操作填充
        po.setDelFlag(0);

        moreFormMapper.insert(po);

        log.info("[MoreForm] 关联表单保存成功: id={}, instId={}, formId={}",
                po.getId(), po.getInstId(), po.getFormId());

        // 5. 构建操作日志（与旧后端一致）
        String changeInfo = buildChangeInfo(request.getFormName(), currentUserName, true);

        return new SaveMoreFormResult(po.getId(), changeInfo);
    }

    // ============================================================
    // 查询方法：获取关联表单列表（只读操作，加 @Transactional(readOnly=true)）
    // ============================================================

    /**
     * 按流程实例ID获取关联表单列表（用于 profile.moreForms）。
     *
     * [HIGH] Issue#3 Fix: 查询结果限制最大 100 条，防止数据量过大导致内存溢出。
     *
     * @param instId 流程实例ID
     * @return 关联表单列表
     */
    @Transactional(readOnly = true)
    public List<MoreFormVO> getMoreFormListByInstId(String instId) {
        if (!StringUtils.hasText(instId)) {
            return new ArrayList<>();
        }
        List<MoreFormPO> poList = moreFormMapper.selectByInstId(instId, 100);
        if (poList != null && poList.size() >= 100) {
            log.warn("[MoreForm] 查询结果达到上限(100条), instId={}, 请考虑分页查询", instId);
        }
        return convertToVOList(poList);
    }

    /**
     * 按流程定义ID+步骤ID获取关联表单列表（用于 FormDetail 初始化）。
     *
     * [HIGH] Issue#3 Fix: 查询结果限制最大 100 条。
     *
     * @param procId 流程定义ID
     * @param stepId 步骤定义Key
     * @return 关联表单列表
     */
    @Transactional(readOnly = true)
    public List<MoreFormVO> getMoreFormListByProcIdAndStepId(String procId, String stepId) {
        if (!StringUtils.hasText(procId) && !StringUtils.hasText(stepId)) {
            return new ArrayList<>();
        }
        List<MoreFormPO> poList;
        if (StringUtils.hasText(procId) && StringUtils.hasText(stepId)) {
            poList = moreFormMapper.selectByProcIdAndStepId(procId, stepId, 100);
            if (poList != null && poList.size() >= 100) {
                log.warn("[MoreForm] 查询结果达到上限(100条), procId={}, stepId={}", procId, stepId);
            }
        } else {
            // procId 或 stepId 单独传参时，返回空列表（不应该单独传）
            log.warn("[MoreForm] procId 或 stepId 不能单独传参，procId={}, stepId={}", procId, stepId);
            poList = new ArrayList<>();
        }
        return convertToVOList(poList);
    }

    // ============================================================
    // 私有辅助方法
    // ============================================================

    /**
     * 将 PO 列表转换为 VO 列表
     */
    private List<MoreFormVO> convertToVOList(List<MoreFormPO> poList) {
        if (poList == null || poList.isEmpty()) {
            return new ArrayList<>();
        }
        return poList.stream().map(this::convertToVO).collect(Collectors.toList());
    }

    /**
     * 将 PO 转换为 VO
     */
    private MoreFormVO convertToVO(MoreFormPO po) {
        if (po == null) return null;
        MoreFormVO vo = new MoreFormVO();
        vo.setId(po.getId());
        vo.setInstId(po.getInstId());
        vo.setProcId(po.getProcId());
        vo.setStepId(po.getStepId());
        vo.setFormId(po.getFormId());
        vo.setFormVersion(po.getFormVersion());
        vo.setFormName(po.getFormName());
        vo.setCreateUserId(po.getCreateUserId());
        vo.setCreateUserName(po.getCreateUserName());
        vo.setCreateTime(po.getCreateTime());
        return vo;
    }

    /**
     * 获取当前登录用户ID。
     *
     * 使用 RuoYi V5 标准方式：
     * - LoginHelper.getUserId() 从 token extra 中获取纯数字 userId
     * - 兜底：返回 SYSTEM_USER_ID (1L)
     */
    private Long getCurrentUserId() {
        try {
            Long userId = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            if (userId != null) {
                return userId;
            }
        } catch (Exception e) {
            log.warn("[MoreForm] 通过 LoginHelper.getUserId() 获取用户ID失败: {}", e.getMessage());
        }
        return SYSTEM_USER_ID;
    }

    /**
     * 获取当前登录用户姓名。
     *
     * 使用 RuoYi V5 标准方式：
     * - LoginHelper.getUsername() 从 SecurityConstants 中获取用户名
     * - 兜底：返回 DEFAULT_USER_NAME ("系统用户")
     */
    private String getCurrentUserName() {
        try {
            String userName = org.flowengine.common.satoken.utils.LoginHelper.getUsername();
            if (StringUtils.hasText(userName)) {
                return userName;
            }
        } catch (Exception e) {
            log.warn("[MoreForm] 通过 LoginHelper.getUsername() 获取用户名失败: {}", e.getMessage());
        }
        return DEFAULT_USER_NAME;
    }

    /**
     * 构建操作变更日志（与旧后端格式一致）。
     *
     * 旧后端格式：
     * "{用户名}新增多页面" 或 "{用户名}更新多页面"
     */
    private String buildChangeInfo(String formName, String userName, boolean isNew) {
        StringBuilder builder = new StringBuilder();
        builder.append(userName);
        builder.append(isNew ? "新增多页面" : "更新多页面");
        if (StringUtils.hasText(formName)) {
            builder.append("：");
            builder.append(formName);
        }
        return builder.toString();
    }

    // ============================================================
    // 内部类：保存结果
    // ============================================================

    /**
     * 保存结果
     */
    public static class SaveMoreFormResult {
        /** 关联记录ID */
        private Long id;
        /** 操作变更日志 */
        private String changeInfo;

        public SaveMoreFormResult(Long id, String changeInfo) {
            this.id = id;
            this.changeInfo = changeInfo;
        }

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getChangeInfo() { return changeInfo; }
        public void setChangeInfo(String changeInfo) { this.changeInfo = changeInfo; }
    }
}
