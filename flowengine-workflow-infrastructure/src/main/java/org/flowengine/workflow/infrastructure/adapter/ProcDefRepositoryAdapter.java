package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcDef;
import org.flowengine.workflow.domain.repository.ProcDefRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcDefMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcDefPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程定义仓储适配器（DDD Infrastructure 层）
 * <p>
 * 将 ProcDefPO 与领域模型 ProcDef 逐字段互转，通过 ProcDefMapper 操作 fe_wf_proc_def 表。
 * Wrapper 构建逐条对应迁移前 ProcessDefineApplicationService 各调用点的条件。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class ProcDefRepositoryAdapter implements ProcDefRepository {

    private final ProcDefMapper procDefMapper;

    @Override
    public List<ProcDef> queryPage(String procDefKey, String procDefName, String categoryId,
                                   Integer status, int pageNum, int pageSize) {
        LambdaQueryWrapper<ProcDefPO> wrapper = new LambdaQueryWrapper<>();

        if (procDefKey != null && !procDefKey.isBlank()) {
            wrapper.eq(ProcDefPO::getProcDefKey, procDefKey);
        }
        if (procDefName != null && !procDefName.isBlank()) {
            wrapper.like(ProcDefPO::getProcDefName, procDefName);
        }
        if (categoryId != null && !categoryId.isBlank()) {
            wrapper.eq(ProcDefPO::getCategoryId, categoryId);
        }
        if (status != null) {
            wrapper.eq(ProcDefPO::getStatus, status);
        }

        wrapper.eq(ProcDefPO::getDelFlag, 0)
                .orderByDesc(ProcDefPO::getCreateTime);

        int offset = (pageNum - 1) * pageSize;
        List<ProcDefPO> poList = procDefMapper.selectPage(
                new Page<>(offset / pageSize + 1, pageSize),
                wrapper
        ).getRecords();
        return toDomainList(poList);
    }

    @Override
    public ProcDef findById(Long id) {
        return toDomain(procDefMapper.selectById(id));
    }

    @Override
    public ProcDef findByProcDefKey(String procDefKey) {
        return toDomain(procDefMapper.selectByProcDefKey(procDefKey));
    }

    @Override
    public List<ProcDef> findAllPublished() {
        return toDomainList(procDefMapper.selectAllPublished());
    }

    @Override
    public Integer findMaxVersion(String procDefKey) {
        return procDefMapper.selectMaxVersion(procDefKey);
    }

    @Override
    public ProcDef save(ProcDef procDef) {
        ProcDefPO po = toPO(procDef);
        procDefMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public void update(ProcDef procDef) {
        procDefMapper.updateById(toPO(procDef));
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<ProcDef> toDomainList(List<ProcDefPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(ProcDefRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化对象转领域模型（逐字段，禁反射/BeanUtils）。
     */
    private static ProcDef toDomain(ProcDefPO po) {
        if (po == null) {
            return null;
        }
        return ProcDef.builder()
                .id(po.getId())
                .procDefKey(po.getProcDefKey())
                .procDefName(po.getProcDefName())
                .version(po.getVersion())
                .categoryId(po.getCategoryId())
                .categoryName(po.getCategoryName())
                .description(po.getDescription())
                .status(po.getStatus())
                .modelEditorJson(po.getModelEditorJson())
                .modelSvgXml(po.getModelSvgXml())
                .formJson(po.getFormJson())
                .formType(po.getFormType())
                .externalUse(po.getExternalUse())
                .tenantId(po.getTenantId())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .remark(po.getRemark())
                .build();
    }

    /**
     * 领域模型转持久化对象（逐字段，禁反射/BeanUtils）。
     */
    private static ProcDefPO toPO(ProcDef procDef) {
        if (procDef == null) {
            return null;
        }
        ProcDefPO po = new ProcDefPO();
        po.setId(procDef.getId());
        po.setProcDefKey(procDef.getProcDefKey());
        po.setProcDefName(procDef.getProcDefName());
        po.setVersion(procDef.getVersion());
        po.setCategoryId(procDef.getCategoryId());
        po.setCategoryName(procDef.getCategoryName());
        po.setDescription(procDef.getDescription());
        po.setStatus(procDef.getStatus());
        po.setModelEditorJson(procDef.getModelEditorJson());
        po.setModelSvgXml(procDef.getModelSvgXml());
        po.setFormJson(procDef.getFormJson());
        po.setFormType(procDef.getFormType());
        po.setExternalUse(procDef.getExternalUse());
        po.setTenantId(procDef.getTenantId());
        po.setCreateBy(procDef.getCreateBy());
        po.setCreateTime(procDef.getCreateTime());
        po.setUpdateBy(procDef.getUpdateBy());
        po.setUpdateTime(procDef.getUpdateTime());
        po.setDelFlag(procDef.getDelFlag());
        po.setRemark(procDef.getRemark());
        return po;
    }
}
