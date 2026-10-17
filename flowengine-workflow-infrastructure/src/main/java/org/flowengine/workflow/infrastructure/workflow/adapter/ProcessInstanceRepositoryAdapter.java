package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.model.instance.ProcessInstanceStatusEnum;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程实例仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@Primary
@RequiredArgsConstructor
public class ProcessInstanceRepositoryAdapter implements ProcessInstanceRepository {

    private final InstInfoMapper instInfoMapper;

    @Override
    public ProcessInstance save(ProcessInstance instance) {
        InstInfoPO po = convertToPO(instance);
        instInfoMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public ProcessInstance update(ProcessInstance instance) {
        InstInfoPO po = convertToPO(instance);
        instInfoMapper.updateByInstId(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<ProcessInstance> findById(String id) {
        InstInfoPO po = instInfoMapper.selectByInstId(id);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public Optional<ProcessInstance> findByBusinessKey(String businessKey) {
        InstInfoPO po = instInfoMapper.selectByBusinessKey(businessKey);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public Optional<ProcessInstance> findByTaskId(String taskId) {
        InstInfoPO po = instInfoMapper.selectByTaskId(taskId);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<ProcessInstance> findByStartUserId(String startUserId) {
        List<InstInfoPO> pos = instInfoMapper.selectByStarter(startUserId, 0, 100);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public List<ProcessInstance> findByProcessDefinitionKey(String processDefinitionKey) {
        InstInfoPO po = instInfoMapper.selectByProcKey(processDefinitionKey);
        if (po != null) {
            return List.of(convertToDomain(po));
        }
        return List.of();
    }

    @Override
    public Optional<ProcessInstance> findByProcKey(String procKey) {
        InstInfoPO po = instInfoMapper.selectByProcKey(procKey);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<ProcessInstance> findByStarterAndProcKey(String starter, String procKey, int limit) {
        // 使用 MyBatis-Plus 的 LambdaQueryWrapper 构建查询条件
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                .eq(InstInfoPO::getDeleteStatus, 0)
                .eq(InstInfoPO::getStarter, starter)
                .eq(InstInfoPO::getProcKey, procKey)
                .orderByDesc(InstInfoPO::getStartime)
                .last("LIMIT " + limit);
        
        List<InstInfoPO> pos = instInfoMapper.selectList(wrapper);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public void delete(String id) {
        instInfoMapper.physicalDeleteByInstId(id);
    }

    /**
     * PO 转 领域模型
     */
    private ProcessInstance convertToDomain(InstInfoPO po) {
        if (po == null) {
            return null;
        }
        return ProcessInstance.builder()
                .id(po.getInstId())
                .name(po.getName())
                .startUserId(po.getStarter())
                .starter(po.getStarter())
                .urgency(po.getUrgency())
                .procId(po.getProcId())
                .procKey(po.getProcKey())
                .currentStepId(po.getCurrentStepId())
                .currentStepName(po.getCurrentStepName())
                .taskid(po.getTaskid())
                .sn(po.getSn())
                .businessKey(po.getBusinessKey())
                .businessType(po.getBusinessType())
                .status(ProcessInstanceStatusEnum.fromDbCode(po.getStatus()))
                .holdUpStatus(po.getHoldUpStatus())
                .timeOutStatus(po.getTimeOutStatus())
                .deleteStatus(po.getDeleteStatus())
                .workNameExpression(po.getWorkNameExpression())
                .stepFormInfo(po.getStepFormInfo())
                .formId(po.getFormId())
                .frmVer(po.getFrmVer())
                .tenantId(po.getTenantId() != null ? String.valueOf(po.getTenantId()) : null)
                .startime(po.getStartime())
                .updateTime(po.getUpdateTime())
                .build();
    }

    /**
     * 领域模型 转 PO
     */
    private InstInfoPO convertToPO(ProcessInstance instance) {
        if (instance == null) {
            return null;
        }
        InstInfoPO po = new InstInfoPO();
        po.setInstId(instance.getId());
        po.setName(instance.getName());
        po.setStarter(instance.getStarter() != null ? instance.getStarter() : instance.getStartUserId());
        po.setUrgency(instance.getUrgency());
        po.setProcId(instance.getProcId());
        po.setProcKey(instance.getProcKey());
        po.setCurrentStepId(instance.getCurrentStepId());
        po.setCurrentStepName(instance.getCurrentStepName());
        po.setTaskid(instance.getTaskid());
        po.setSn(instance.getSn());
        po.setBusinessKey(instance.getBusinessKey());
        po.setBusinessType(instance.getBusinessType());
        // 20261016-chenweihua：原先是 Integer.parseInt(instance.getStatus())，
        // 而 ProcessInstance.status 存的是领域语义名（"RUNNING"/"SUSPENDED"/"TERMINATED"/"CANCELLED"），
        // 与 fe_wf_inst_info.status 的 Integer 列对不上 —— 挂起/激活/终止/取消四条路径全部抛
        // NumberFormatException，且异常发生在 @Transactional 方法内，整笔事务回滚。
        // 改为走 ProcessInstanceStatusEnum 的显式映射。
        po.setStatus(ProcessInstanceStatusEnum.toDbCode(instance.getStatus()));
        po.setHoldUpStatus(instance.getHoldUpStatus());
        po.setTimeOutStatus(instance.getTimeOutStatus());
        po.setDeleteStatus(instance.getDeleteStatus());
        po.setWorkNameExpression(instance.getWorkNameExpression());
        po.setStepFormInfo(instance.getStepFormInfo());
        po.setFormId(instance.getFormId());
        po.setFrmVer(instance.getFrmVer());
        po.setTenantId(instance.getTenantId() != null ? Long.parseLong(instance.getTenantId()) : null);
        po.setStartime(instance.getStartime());
        po.setUpdateTime(instance.getUpdateTime());
        return po;
    }
}
