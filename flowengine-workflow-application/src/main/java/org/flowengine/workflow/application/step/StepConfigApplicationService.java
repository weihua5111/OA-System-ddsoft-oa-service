package org.flowengine.workflow.application.step;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.*;
import org.flowengine.workflow.infrastructure.workflow.mapper.OaStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OaVStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowWorkNameExpressionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OaStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OaVStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowWorkNameExpressionPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 步骤配置应用服务
 *
 * <p>20260802-清理：原类里 StepConfigDTO / StepConfigSaveRequest / BatchStepConfigSaveRequest /
 * CopyStepConfigRequest 4 个 DTO 及其支撑方法（getStepConfig / saveStepConfig / batchSaveConfig /
 * copyStepConfig / getProcessSteps / deleteStepConfig）都是从未被前端 / 后端其他模块调用的
 * "空实现 / 返回 hardcoded dummy" 死代码，连带 BasicConfig / OpinionConfig / TimeLimitConfig /
 * FormConfig 4 个仅在此使用的内部 DTO 一起删除。
 *
 * <p>本服务现在只保留 OA 步骤相关方法（getOaStepsByModelId / saveOaStep / deleteOaStep /
 * getOaVStepsByModelId / saveOaVStep / deleteOaVStep / getWorkNameExpressions /
 * saveWorkNameExpression / deleteWorkNameExpression）。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class StepConfigApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StepConfigApplicationService.class);

    // ==================== OA 步骤配置方法 ====================

    private final OaStepMapper oaStepMapper;
    private final OaVStepMapper oaVStepMapper;
    private final WorkflowWorkNameExpressionMapper workNameExpressionMapper;

    /**
     * 获取模型OA步骤列表
     *
     * @param modelid 模型ID
     * @return OA步骤DTO列表
     */
    public List<OaStepDTO> getOaStepsByModelId(String modelid) {
        List<OaStepPO> poList = oaStepMapper.selectByModelId(modelid);
        return poList.stream()
            .map(po -> new OaStepDTO(
                po.getId(),
                po.getModelid(),
                po.getStepid(),
                po.getName(),
                po.getOrdnum(),
                po.getVstepid(),
                po.getCreateTime(),
                po.getUpdateTime()
            ))
            .toList();
    }

    /**
     * 保存OA步骤
     *
     * @param request 保存请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveOaStep(OaStepSaveRequest request) {
        log.info("保存OA步骤: modelid={}, stepid={}, name={}", request.getModelid(), request.getStepid(), request.getName());
        if (request.getId() != null) {
            oaStepMapper.updateOaStep(
                request.getId(),
                request.getModelid(),
                request.getStepid(),
                request.getName(),
                request.getOrdnum(),
                request.getVstepid()
            );
        } else {
            oaStepMapper.insertOaStep(
                request.getModelid(),
                request.getStepid(),
                request.getName(),
                request.getOrdnum(),
                request.getVstepid()
            );
        }
    }

    /**
     * 删除OA步骤
     *
     * @param id OA步骤ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteOaStep(Long id) {
        log.info("删除OA步骤: id={}", id);
        oaStepMapper.deleteById(id);
    }

    /**
     * 获取模型OA虚拟步骤列表
     *
     * @param modelid 模型ID
     * @return OA虚拟步骤DTO列表
     */
    public List<OaVStepDTO> getOaVStepsByModelId(String modelid) {
        List<OaVStepPO> poList = oaVStepMapper.selectByModelId(modelid);
        return poList.stream()
            .map(po -> new OaVStepDTO(
                po.getId(),
                po.getModelid(),
                po.getStepid(),
                po.getVstepid(),
                po.getVstepname(),
                po.getType(),
                po.getConditionExpr(),
                po.getAssignType(),
                po.getAssignValue(),
                po.getStepConfig(),
                po.getCreateTime(),
                po.getUpdateTime()
            ))
            .toList();
    }

    /**
     * 保存OA虚拟步骤
     *
     * @param request 保存请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveOaVStep(OaVStepSaveRequest request) {
        log.info("保存OA虚拟步骤: modelid={}, stepid={}, vstepid={}", request.getModelid(), request.getStepid(), request.getVstepid());
        if (request.getId() != null) {
            oaVStepMapper.updateOaVStep(
                request.getId(),
                request.getVstepname(),
                request.getType(),
                request.getConditionExpr(),
                request.getAssignType(),
                request.getAssignValue(),
                request.getStepConfig()
            );
        } else {
            oaVStepMapper.insertOaVStep(
                request.getModelid(),
                request.getStepid(),
                request.getVstepid(),
                request.getVstepname(),
                request.getType(),
                request.getConditionExpr(),
                request.getAssignType(),
                request.getAssignValue(),
                request.getStepConfig()
            );
        }
    }

    /**
     * 删除OA虚拟步骤
     *
     * @param id OA虚拟步骤ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteOaVStep(Long id) {
        log.info("删除OA虚拟步骤: id={}", id);
        oaVStepMapper.deleteById(id);
    }

    /**
     * 获取工作名称表达式列表
     *
     * @param procId 流程定义ID
     * @return 工作名称表达式DTO列表
     */
    public List<WorkflowWorkNameExpressionDTO> getWorkNameExpressions(String procId) {
        List<WorkflowWorkNameExpressionPO> poList = workNameExpressionMapper.selectByProcId(procId);
        return poList.stream()
            .map(po -> new WorkflowWorkNameExpressionDTO(
                po.getId(),
                po.getProcId(),
                po.getExpressionText(),
                po.getExpressionName(),
                po.getIsDefault(),
                po.getCreateUser(),
                po.getCreateTime(),
                po.getUpdateTime()
            ))
            .toList();
    }

    /**
     * 保存工作名称表达式
     *
     * @param request 保存请求
     * @param createUser 创建人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveWorkNameExpression(WorkflowWorkNameExpressionSaveRequest request, Long createUser) {
        log.info("保存工作名称表达式: procId={}, expressionName={}", request.getProcId(), request.getExpressionName());
        if (request.getId() != null) {
            if (Boolean.TRUE.equals(request.getIsDefault())) {
                workNameExpressionMapper.clearDefaultByProcId(request.getProcId());
            }
            workNameExpressionMapper.updateExpression(
                request.getId(),
                request.getExpressionText(),
                request.getExpressionName(),
                request.getIsDefault()
            );
        } else {
            if (Boolean.TRUE.equals(request.getIsDefault())) {
                workNameExpressionMapper.clearDefaultByProcId(request.getProcId());
            }
            workNameExpressionMapper.insertExpression(
                request.getProcId(),
                request.getExpressionText(),
                request.getExpressionName(),
                request.getIsDefault(),
                createUser
            );
        }
    }

    /**
     * 删除工作名称表达式
     *
     * @param id 表达式ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteWorkNameExpression(Long id) {
        log.info("删除工作名称表达式: id={}", id);
        workNameExpressionMapper.deleteById(id);
    }
}
