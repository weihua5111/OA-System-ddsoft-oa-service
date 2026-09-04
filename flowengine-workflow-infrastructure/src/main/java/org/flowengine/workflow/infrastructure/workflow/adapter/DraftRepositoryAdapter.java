package org.flowengine.workflow.infrastructure.workflow.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.Draft;
import org.flowengine.workflow.domain.repository.DraftRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.DraftMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.DraftPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程草稿仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class DraftRepositoryAdapter implements DraftRepository {

    private final DraftMapper draftMapper;

    @Override
    public Draft save(Draft draft) {
        DraftPO po = convertToPO(draft);
        draftMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public Draft update(Draft draft) {
        DraftPO po = convertToPO(draft);
        draftMapper.updateById(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<Draft> findById(String id) {
        DraftPO po = draftMapper.selectByDraftId(id);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<Draft> findByStarter(String starter) {
        List<DraftPO> pos = draftMapper.selectByStarter(starter);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<Draft> findByProcKeyAndStarter(String procKey, String starter) {
        DraftPO po = draftMapper.selectByProcKeyAndStarter(procKey, starter);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public Optional<Draft> findByBusinessKey(String businessKey) {
        DraftPO po = draftMapper.selectByBusinessKey(businessKey);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public void delete(String id) {
        DraftPO po = draftMapper.selectByDraftId(id);
        if (po != null) {
            po.setDelFlag(1);
            po.setUpdateTime(java.time.LocalDateTime.now());
            draftMapper.updateById(po);
        }
    }

    @Override
    public void deleteByProcKey(String procKey) {
        draftMapper.deleteByProcKey(procKey);
    }

    /**
     * PO 转 领域模型
     */
    private Draft convertToDomain(DraftPO po) {
        if (po == null) {
            return null;
        }
        return Draft.builder()
                .id(po.getId())
                .draftId(po.getDraftId())
                .procKey(po.getProcKey())
                .procId(po.getProcId())
                .procName(po.getProcName())
                .title(po.getTitle())
                .formData(po.getFormData())
                .starter(po.getStarter())
                .urgency(po.getUrgency())
                .businessType(po.getBusinessType())
                .businessKey(po.getBusinessKey())
                .extendData(po.getExtendData())
                .tenantId(po.getTenantId())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型 转 PO
     */
    private DraftPO convertToPO(Draft draft) {
        if (draft == null) {
            return null;
        }
        DraftPO po = new DraftPO();
        po.setId(draft.getId());
        po.setDraftId(draft.getDraftId());
        po.setProcKey(draft.getProcKey());
        po.setProcId(draft.getProcId());
        po.setProcName(draft.getProcName());
        po.setTitle(draft.getTitle());
        po.setFormData(draft.getFormData());
        po.setStarter(draft.getStarter());
        po.setUrgency(draft.getUrgency());
        po.setBusinessType(draft.getBusinessType());
        po.setBusinessKey(draft.getBusinessKey());
        po.setExtendData(draft.getExtendData());
        po.setTenantId(draft.getTenantId());
        po.setCreateTime(draft.getCreateTime());
        po.setUpdateTime(draft.getUpdateTime());
        po.setDelFlag(draft.getDelFlag());
        return po;
    }
}
