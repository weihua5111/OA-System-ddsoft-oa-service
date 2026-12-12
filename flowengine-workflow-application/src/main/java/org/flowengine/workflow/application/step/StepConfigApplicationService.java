package org.flowengine.workflow.application.step;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.*;
import org.flowengine.workflow.domain.model.definition.WorkNameExpression;
import org.flowengine.workflow.domain.model.step.OaStep;
import org.flowengine.workflow.domain.model.step.OaVStep;
import org.flowengine.workflow.domain.repository.OaStepRepository;
import org.flowengine.workflow.domain.repository.OaVStepRepository;
import org.flowengine.workflow.domain.repository.WorkNameExpressionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 步骤配置应用服务
 *
 * <p>：原类里 StepConfigDTO / StepConfigSaveRequest / BatchStepConfigSaveRequest /
 * CopyStepConfigRequest 4 个 DTO 及其支撑方法（getStepConfig / saveStepConfig / batchSaveConfig /
 * copyStepConfig / getProcessSteps / deleteStepConfig）都是从未被前端 / 后端其他模块调用的
 * "空实现 / 返回 hardcoded dummy" 死代码，连带 BasicConfig / OpinionConfig / TimeLimitConfig /
 * FormConfig 4 个仅在此使用的内部 DTO 一起删除。
 *
 * <p>本服务现在只保留 OA 步骤相关方法（getOaStepsByModelId / saveOaStep / deleteOaStep /
 * getOaVStepsByModelId / saveOaVStep / deleteOaVStep / getWorkNameExpressions /
 * saveWorkNameExpression / deleteWorkNameExpression）。
 *
 */
@Service
@RequiredArgsConstructor
public class StepConfigApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StepConfigApplicationService.class);

    // ==================== OA 步骤配置方法 ====================

    // 第九批端口化：三个 Mapper 直连换成 domain 端口（OaStep/OaVStep 复用既有端口，
    // OaVStepRepository 补 deleteById；WorkNameExpressionRepository.findByProcId
    // 即原 selectByProcId 的等价转发），DTO 装配字段集逐字不变。
    private final OaStepRepository oaStepRepository;
    private final OaVStepRepository oaVStepRepository;
    private final WorkNameExpressionRepository workNameExpressionRepository;

    /**
     * 获取模型OA步骤列表
     *
     * @param modelid 模型ID
     * @return OA步骤DTO列表
     */
    public List<OaStepDTO> getOaStepsByModelId(String modelid) {
        List<OaStep> poList = oaStepRepository.selectByModelId(modelid);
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
            oaStepRepository.updateOaStep(
                request.getId(),
                request.getModelid(),
                request.getStepid(),
                request.getName(),
                request.getOrdnum(),
                request.getVstepid()
            );
        } else {
            oaStepRepository.insertOaStep(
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
        oaStepRepository.deleteById(id);
    }

    /**
     * 获取模型OA虚拟步骤列表
     *
     * @param modelid 模型ID
     * @return OA虚拟步骤DTO列表
     */
    public List<OaVStepDTO> getOaVStepsByModelId(String modelid) {
        List<OaVStep> poList = oaVStepRepository.selectByModelId(modelid);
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
            oaVStepRepository.updateOaVStep(
                request.getId(),
                request.getVstepname(),
                request.getType(),
                request.getConditionExpr(),
                request.getAssignType(),
                request.getAssignValue(),
                request.getStepConfig()
            );
        } else {
            oaVStepRepository.insertOaVStep(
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
        oaVStepRepository.deleteById(id);
    }

    /**
     * 获取工作名称表达式列表
     *
     * @param procId 流程定义ID
     * @return 工作名称表达式DTO列表
     */
    public List<WorkflowWorkNameExpressionDTO> getWorkNameExpressions(String procId) {
        List<WorkNameExpression> poList = workNameExpressionRepository.findByProcId(procId);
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
                workNameExpressionRepository.clearDefaultByProcId(request.getProcId());
            }
            workNameExpressionRepository.updateExpression(
                request.getId(),
                request.getExpressionText(),
                request.getExpressionName(),
                request.getIsDefault()
            );
        } else {
            if (Boolean.TRUE.equals(request.getIsDefault())) {
                workNameExpressionRepository.clearDefaultByProcId(request.getProcId());
            }
            workNameExpressionRepository.insertExpression(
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
        workNameExpressionRepository.deleteById(id);
    }
}
