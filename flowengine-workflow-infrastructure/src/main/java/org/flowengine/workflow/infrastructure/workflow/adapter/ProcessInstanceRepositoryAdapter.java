package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.model.instance.ProcessInstanceStatusEnum;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
        if (po == null) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        // fe_wf_inst_info 多数 NOT NULL 列有默认值，但 inst_id 默认是空串：
        // 空串行能插进去，却会让后续按 inst_id 的详情、待办、启动快照全部查不到。
        // proc_id / proc_key 由调用方传入（缺失时不能凭空造），其余字段在这里兜底，
        // 保证任何调用方 save() 出来的都是一条可用实例，而不是靠 DB 默认值蒙混过关。
        if (po.getInstId() == null || po.getInstId().isBlank()) {
            po.setInstId(UUID.randomUUID().toString().replace("-", ""));
        }
        if (po.getProcessName() == null || po.getProcessName().isBlank()) {
            po.setProcessName(po.getName());
        }
        if (po.getSn() == null || po.getSn().isBlank()) {
            po.setSn("SN" + System.currentTimeMillis());
        }
        if (po.getNum() == null || po.getNum().isBlank()) {
            po.setNum("NUM" + System.currentTimeMillis());
        }
        if (po.getStartime() == null) {
            po.setStartime(now);
        }
        if (po.getCreateTime() == null) {
            po.setCreateTime(now);
        }
        // 新建实例统一落「申请中」(1)：/task/* 的列表与角标口径精确按 status=1 统计，
        // 而领域状态 RUNNING 经枚举映射是 2（执行中），直接入库会让刚发起的实例在列表里查不到。
        // 这里只在 save 路径归一，update 路径仍按领域状态如实映射。
        if (po.getStatus() == null || po.getStatus() == ProcessInstanceStatusEnum.RUNNING.getDbCode()) {
            po.setStatus(ProcessInstanceStatusEnum.APPLY.getDbCode());
        }
        if (po.getHoldUpStatus() == null) {
            po.setHoldUpStatus(0);
        }
        if (po.getTimeOutStatus() == null) {
            po.setTimeOutStatus(0);
        }
        if (po.getDeleteStatus() == null) {
            po.setDeleteStatus(0);
        }
        if (po.getDelFlag() == null) {
            po.setDelFlag(0);
        }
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
        po.setTenantId(parseTenantId(instance.getTenantId()));
        po.setStartime(instance.getStartime());
        po.setUpdateTime(instance.getUpdateTime());
        return po;
    }

    /** tenantId 在领域模型里是字符串，非数字时不能让 Long.parseLong 把整个发起流程打断 */
    private Long parseTenantId(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(tenantId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
