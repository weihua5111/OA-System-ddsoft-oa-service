package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.form.MoreForm;
import org.flowengine.workflow.domain.repository.MoreFormRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.MoreFormMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.MoreFormPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 关联表单（MoreForm）仓储适配器实现
 * <p>
 * 通过 {@link MoreFormMapper} 操作 fe_wf_more_form 表，只做 PO 与领域模型逐字段互转，
 * SQL 条件与 limit 一字不加不减。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class MoreFormRepositoryAdapter implements MoreFormRepository {

    private final MoreFormMapper moreFormMapper;

    @Override
    public int countByInstIdAndFormId(String instId, Long formId, Integer formVersion) {
        return moreFormMapper.countByInstIdAndFormId(instId, formId, formVersion);
    }

    @Override
    public MoreForm insert(MoreForm form) {
        MoreFormPO po = toPO(form);
        moreFormMapper.insert(po);
        // MP ASSIGN_ID 会把生成的主键回填到 po 上，转回领域模型带回 id
        return toDomain(po);
    }

    @Override
    public List<MoreForm> findByInstId(String instId, int limit) {
        return toDomainList(moreFormMapper.selectByInstId(instId, limit));
    }

    @Override
    public List<MoreForm> findByProcIdAndStepId(String procId, String stepId, int limit) {
        return toDomainList(moreFormMapper.selectByProcIdAndStepId(procId, stepId, limit));
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<MoreForm> toDomainList(List<MoreFormPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化模型转领域模型（逐字段手写，禁反射/BeanUtils）。
     */
    private MoreForm toDomain(MoreFormPO po) {
        if (po == null) {
            return null;
        }
        return MoreForm.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .procId(po.getProcId())
                .stepId(po.getStepId())
                .formId(po.getFormId())
                .formVersion(po.getFormVersion())
                .formName(po.getFormName())
                .createUserId(po.getCreateUserId())
                .createUserName(po.getCreateUserName())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型转持久化模型（逐字段手写，禁反射/BeanUtils）。
     */
    private MoreFormPO toPO(MoreForm form) {
        if (form == null) {
            return null;
        }
        MoreFormPO po = new MoreFormPO();
        po.setId(form.getId());
        po.setInstId(form.getInstId());
        po.setProcId(form.getProcId());
        po.setStepId(form.getStepId());
        po.setFormId(form.getFormId());
        po.setFormVersion(form.getFormVersion());
        po.setFormName(form.getFormName());
        po.setCreateUserId(form.getCreateUserId());
        po.setCreateUserName(form.getCreateUserName());
        po.setCreateTime(form.getCreateTime());
        po.setUpdateTime(form.getUpdateTime());
        po.setDelFlag(form.getDelFlag());
        return po;
    }
}
