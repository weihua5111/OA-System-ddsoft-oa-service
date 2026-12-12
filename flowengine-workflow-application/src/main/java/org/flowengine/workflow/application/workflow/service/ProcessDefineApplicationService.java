package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.model.util.BpmnValidationExceptionTranslator;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.vo.ProcDefVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.ProcDef;
import org.flowengine.workflow.domain.repository.ProcDefRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 流程定义应用服务
 *
 * <p>20261213-chenweihua：AD-002 第十一批端口化。发布的引擎部署由
 * FlowableEngineService 直连换成 FlowableEngineGateway.deployProcess（同一四参重载薄委托，
 * 本调用点不消费返回值），四参历史口径与异常翻译路径逐字不变；
 * 行为由 ProcessDefineApplicationServicePublishBehaviorLockTest 先行锁定。
 */
@Service
@RequiredArgsConstructor
public class ProcessDefineApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessDefineApplicationService.class);

    private final ProcDefRepository procDefRepository;
    private final FlowableEngineGateway flowableEngineGateway;

    /**
     * 分页查询流程定义
     */
    public List<ProcDefVO> queryPage(ProcessDefineQueryDTO query) {
        log.info("查询流程定义列表: procDefKey={}, categoryId={}, status={}",
                query.getProcDefKey(), query.getCategoryId(), query.getStatus());

        List<ProcDef> list = procDefRepository.queryPage(
                query.getProcDefKey(), query.getProcDefName(), query.getCategoryId(),
                query.getStatus(), query.getPageNum(), query.getPageSize());
        return WorkflowPOConverter.INSTANCE.toProcDefVOListFromDomain(list);
    }

    public ProcDefVO getById(Long id) {
        log.info("查询流程定义详情: id={}", id);
        ProcDef po = procDefRepository.findById(id);
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("流程定义不存在");
        }
        return WorkflowPOConverter.INSTANCE.toProcDefVOFromDomain(po);
    }

    public ProcDefVO getByProcDefKey(String procDefKey) {
        log.info("根据Key查询流程定义: procDefKey={}", procDefKey);
        ProcDef po = procDefRepository.findByProcDefKey(procDefKey);
        if (po == null) {
            throw new WorkflowBusinessException("流程定义不存在 " + procDefKey);
        }
        return WorkflowPOConverter.INSTANCE.toProcDefVOFromDomain(po);
    }

    public List<ProcDefVO> listPublished() {
        log.info("查询所有已发布的流程定义");
        return WorkflowPOConverter.INSTANCE.toProcDefVOListFromDomain(procDefRepository.findAllPublished());
    }

    /**
     * 创建流程定义
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ProcessDefineCreateDTO dto, String userId) {
        log.info("创建流程定义: procDefKey={}, name={}, userId={}",
                dto.getProcDefKey(), dto.getProcDefName(), userId);

        // 检查Key是否已存在
        ProcDef existing = procDefRepository.findByProcDefKey(dto.getProcDefKey());
        if (existing != null) {
            throw new WorkflowBusinessException("流程定义Key已存在 " + dto.getProcDefKey());
        }

        // 获取最大版本号
        Integer maxVersion = procDefRepository.findMaxVersion(dto.getProcDefKey());

        ProcDef po = new ProcDef();
        po.setProcDefKey(dto.getProcDefKey());
        po.setProcDefName(dto.getProcDefName());
        po.setVersion(maxVersion + 1);
        po.setCategoryId(dto.getCategoryId());
        po.setDescription(dto.getDescription());
        po.setModelEditorJson(dto.getModelEditorJson());
        po.setModelSvgXml(dto.getModelSvgXml());
        po.setFormJson(dto.getFormJson());
        po.setFormType(dto.getFormType() != null ? dto.getFormType() : "custom");
        po.setExternalUse(dto.getExternalUse() != null ? dto.getExternalUse() : "N");
        po.setStatus(0); // 草稿
        po.setDelFlag(0);
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setRemark(dto.getRemark());

        ProcDef saved = procDefRepository.save(po);

        log.info("创建流程定义成功: id={}", saved.getId());
        return saved.getId();
    }

    /**
     * 更新流程定义
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(ProcessDefineUpdateDTO dto, String userId) {
        log.info("更新流程定义: id={}, userId={}", dto.getId(), userId);

        ProcDef po = procDefRepository.findById(dto.getId());
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("流程定义不存在");
        }

        if (dto.getProcDefName() != null) {
            po.setProcDefName(dto.getProcDefName());
        }
        if (dto.getCategoryId() != null) {
            po.setCategoryId(dto.getCategoryId());
        }
        if (dto.getDescription() != null) {
            po.setDescription(dto.getDescription());
        }
        if (dto.getModelEditorJson() != null) {
            po.setModelEditorJson(dto.getModelEditorJson());
        }
        if (dto.getModelSvgXml() != null) {
            po.setModelSvgXml(dto.getModelSvgXml());
        }
        if (dto.getFormJson() != null) {
            po.setFormJson(dto.getFormJson());
        }
        if (dto.getFormType() != null) {
            po.setFormType(dto.getFormType());
        }
        if (dto.getExternalUse() != null) {
            po.setExternalUse(dto.getExternalUse());
        }
        if (dto.getRemark() != null) {
            po.setRemark(dto.getRemark());
        }

        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());

        procDefRepository.update(po);

        log.info("更新流程定义成功: id={}", dto.getId());
    }

    /**
     * 发布流程定义
     */
    @Transactional(rollbackFor = Exception.class)
    public void publish(Long id, String userId) {
        log.info("发布流程定义: id={}, userId={}", id, userId);

        ProcDef po = procDefRepository.findById(id);
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("流程定义不存在");
        }

        // 发布到Flowable引擎（传 version 使 deployment key 唯一，避免 procdef 版本混乱）
        try {
            flowableEngineGateway.deployProcess(po.getProcDefKey(), po.getModelEditorJson(), po.getModelSvgXml(), po.getVersion());
        } catch (Exception e) {
            log.error("发布流程定义失败: procDefKey={}", po.getProcDefKey(), e);
            String friendlyMessage = BpmnValidationExceptionTranslator.translate(e.getMessage());
            if (friendlyMessage == null) {
                friendlyMessage = "发布失败: " + (e.getMessage() == null ? "未知错误" : e.getMessage());
            }
            throw new WorkflowBusinessException(friendlyMessage);
        }

        // 更新状态
        po.setStatus(1); // 已发布
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        procDefRepository.update(po);

        log.info("发布流程定义成功: id={}", id);
    }

    /**
     * 禁用流程定义
     */
    @Transactional(rollbackFor = Exception.class)
    public void disable(Long id, String userId) {
        log.info("禁用流程定义: id={}, userId={}", id, userId);

        ProcDef po = procDefRepository.findById(id);
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("流程定义不存在");
        }

        po.setStatus(2); // 禁用
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        procDefRepository.update(po);

        log.info("禁用流程定义成功: id={}", id);
    }

    /**
     * 删除流程定义
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id, String userId) {
        log.info("删除流程定义: id={}, userId={}", id, userId);

        ProcDef po = procDefRepository.findById(id);
        if (po == null || po.getDelFlag() == 1) {
            throw new WorkflowBusinessException("流程定义不存在");
        }

        po.setDelFlag(1);
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        procDefRepository.update(po);

        log.info("删除流程定义成功: id={}", id);
    }
}
