package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcSetting;
import org.flowengine.workflow.domain.repository.ProcSettingRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcSettingMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcSettingPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程设置仓储适配器实现
 * <p>
 * 将设置领域模型与持久化模型逐字段互转，通过 {@link ProcSettingMapper} 操作 fe_wf_setting 表。
 * Wrapper 构建逐条对应迁移前 ProcessSettingApplicationService 各调用点的条件。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class ProcSettingRepositoryAdapter implements ProcSettingRepository {

    private final ProcSettingMapper procSettingMapper;

    @Override
    public ProcSetting findById(Long id) {
        return toDomain(procSettingMapper.selectById(id));
    }

    @Override
    public ProcSetting findByProcDefKeyAndKey(String procDefKey, String settingKey) {
        return toDomain(procSettingMapper.selectByProcDefKeyAndKey(procDefKey, settingKey));
    }

    @Override
    public ProcSetting save(ProcSetting setting) {
        ProcSettingPO po = toPO(setting);
        procSettingMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public void update(ProcSetting setting) {
        procSettingMapper.updateById(toPO(setting));
    }

    @Override
    public int updateStatus(Long id, Integer status, String updateBy) {
        return procSettingMapper.updateStatus(id, status, updateBy);
    }

    @Override
    public List<ProcSetting> queryPage(Long id, String procDefKey, String settingType, String settingKey,
                                       Integer status, int pageNum, int pageSize) {
        LambdaQueryWrapper<ProcSettingPO> wrapper = new LambdaQueryWrapper<ProcSettingPO>()
                .eq(ProcSettingPO::getDelFlag, 0)
                .orderByDesc(ProcSettingPO::getUpdateTime)
                .orderByDesc(ProcSettingPO::getId);

        if (id != null) {
            wrapper.eq(ProcSettingPO::getId, id);
        }
        if (procDefKey != null && !procDefKey.isBlank()) {
            wrapper.eq(ProcSettingPO::getProcDefKey, procDefKey);
        }
        if (settingType != null && !settingType.isBlank()) {
            wrapper.eq(ProcSettingPO::getSettingType, settingType);
        }
        if (settingKey != null && !settingKey.isBlank()) {
            wrapper.like(ProcSettingPO::getSettingKey, settingKey);
        }
        if (status != null) {
            wrapper.eq(ProcSettingPO::getStatus, status);
        }

        Page<ProcSettingPO> page = procSettingMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return toDomainList(page.getRecords());
    }

    @Override
    public List<ProcSetting> findByProcDefKey(String procDefKey) {
        return toDomainList(procSettingMapper.selectByProcDefKey(procDefKey));
    }

    @Override
    public List<ProcSetting> findByProcDefKeyAndType(String procDefKey, String settingType) {
        return toDomainList(procSettingMapper.selectByProcDefKeyAndType(procDefKey, settingType));
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<ProcSetting> toDomainList(List<ProcSettingPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化模型转领域模型（逐字段，禁反射/BeanUtils）。
     */
    private ProcSetting toDomain(ProcSettingPO po) {
        if (po == null) {
            return null;
        }
        return ProcSetting.builder()
                .id(po.getId())
                .procDefKey(po.getProcDefKey())
                .procDefName(po.getProcDefName())
                .settingType(po.getSettingType())
                .settingKey(po.getSettingKey())
                .settingValue(po.getSettingValue())
                .settingJson(po.getSettingJson())
                .status(po.getStatus())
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
     * 领域模型转持久化模型（逐字段，禁反射/BeanUtils）。
     */
    private ProcSettingPO toPO(ProcSetting setting) {
        if (setting == null) {
            return null;
        }
        ProcSettingPO po = new ProcSettingPO();
        po.setId(setting.getId());
        po.setProcDefKey(setting.getProcDefKey());
        po.setProcDefName(setting.getProcDefName());
        po.setSettingType(setting.getSettingType());
        po.setSettingKey(setting.getSettingKey());
        po.setSettingValue(setting.getSettingValue());
        po.setSettingJson(setting.getSettingJson());
        po.setStatus(setting.getStatus());
        po.setTenantId(setting.getTenantId());
        po.setCreateBy(setting.getCreateBy());
        po.setCreateTime(setting.getCreateTime());
        po.setUpdateBy(setting.getUpdateBy());
        po.setUpdateTime(setting.getUpdateTime());
        po.setDelFlag(setting.getDelFlag());
        po.setRemark(setting.getRemark());
        return po;
    }
}
