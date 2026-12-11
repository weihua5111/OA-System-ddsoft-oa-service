package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.FlowButtonConfig;
import org.flowengine.workflow.domain.repository.FlowButtonConfigRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.FlowButtonConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FlowButtonConfigPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程按钮配置仓储适配器
 * 通过 FlowButtonConfigMapper 操作 fe_wf_button_config 表
 *
 * 开发时间：2026-09-05
 * 作者：chenweihua
 */
@Component
@RequiredArgsConstructor
public class FlowButtonConfigRepositoryAdapter implements FlowButtonConfigRepository {

    private final FlowButtonConfigMapper flowButtonConfigMapper;

    @Override
    public List<FlowButtonConfig> findByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return List.of();
        }
        List<FlowButtonConfigPO> list = flowButtonConfigMapper.selectByDefinitionId(definitionId);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<FlowButtonConfig> findOneByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return Optional.empty();
        }
        FlowButtonConfigPO po = flowButtonConfigMapper.selectOneByDefinitionId(definitionId);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<FlowButtonConfig> findByStepId(Long stepId) {
        if (stepId == null) {
            return List.of();
        }
        List<FlowButtonConfigPO> list = flowButtonConfigMapper.selectByStepId(stepId);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<FlowButtonConfig> findByButtonId(Long buttonId) {
        if (buttonId == null) {
            return Optional.empty();
        }
        FlowButtonConfigPO po = flowButtonConfigMapper.selectByButtonId(buttonId);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<FlowButtonConfig> findByProcId(String procId) {
        if (procId == null || procId.isBlank()) {
            return List.of();
        }
        List<FlowButtonConfigPO> list = flowButtonConfigMapper.selectByProcId(procId);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<FlowButtonConfig> findByButtonCode(String buttonCode, String definitionId) {
        if (buttonCode == null || buttonCode.isBlank() || definitionId == null || definitionId.isBlank()) {
            return Optional.empty();
        }
        FlowButtonConfigPO po = flowButtonConfigMapper.selectByButtonCode(buttonCode, definitionId);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<FlowButtonConfig> findByButtonType(String buttonType, String definitionId) {
        if (buttonType == null || buttonType.isBlank() || definitionId == null || definitionId.isBlank()) {
            return List.of();
        }
        List<FlowButtonConfigPO> list = flowButtonConfigMapper.selectByButtonType(buttonType, definitionId);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public int countByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return 0;
        }
        return flowButtonConfigMapper.countByDefinitionId(definitionId);
    }

    @Override
    public List<FlowButtonConfig> findVisibleByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return List.of();
        }
        List<FlowButtonConfigPO> list = flowButtonConfigMapper.selectVisibleByDefinitionId(definitionId);
        if (list == null) {
            return List.of();
        }
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public FlowButtonConfig save(FlowButtonConfig config) {
        if (config == null) {
            return null;
        }
        FlowButtonConfigPO po = toPO(config);
        flowButtonConfigMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public FlowButtonConfig update(FlowButtonConfig config) {
        if (config == null) {
            return null;
        }
        FlowButtonConfigPO po = toPO(config);
        flowButtonConfigMapper.updateById(po);
        return toDomain(po);
    }

    @Override
    public void delete(Long id) {
        if (id == null) {
            return;
        }
        flowButtonConfigMapper.deleteById(id, "system");
    }

    @Override
    public void deleteByDefinitionId(String definitionId) {
        if (definitionId == null || definitionId.isBlank()) {
            return;
        }
        flowButtonConfigMapper.deleteByDefinitionId(definitionId, "system");
    }

    /**
     * PO 转领域模型
     */
    private FlowButtonConfig toDomain(FlowButtonConfigPO po) {
        if (po == null) {
            return null;
        }
        return FlowButtonConfig.builder()
                .id(po.getId())
                .buttonId(po.getButtonId())
                .definitionId(po.getDefinitionId())
                .stepId(po.getStepId())
                .procId(po.getProcId())
                .buttonType(po.getButtonType())
                .buttonCode(po.getButtonCode())
                .buttonName(po.getButtonName())
                .buttonIcon(po.getButtonIcon())
                .buttonColor(po.getButtonColor())
                .buttonAction(po.getButtonAction())
                .actionParams(po.getActionParams())
                .isVisible(po.getIsVisible())
                .isEnabled(po.getIsEnabled())
                .sortOrder(po.getSortOrder())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .remark(po.getRemark())
                .config(po.getConfig())
                .build();
    }

    /**
     * 领域模型转PO
     */
    private FlowButtonConfigPO toPO(FlowButtonConfig domain) {
        if (domain == null) {
            return null;
        }
        FlowButtonConfigPO po = new FlowButtonConfigPO();
        po.setId(domain.getId());
        po.setButtonId(domain.getButtonId());
        po.setDefinitionId(domain.getDefinitionId());
        po.setStepId(domain.getStepId());
        po.setProcId(domain.getProcId());
        po.setButtonType(domain.getButtonType());
        po.setButtonCode(domain.getButtonCode());
        po.setButtonName(domain.getButtonName());
        po.setButtonIcon(domain.getButtonIcon());
        po.setButtonColor(domain.getButtonColor());
        po.setButtonAction(domain.getButtonAction());
        po.setActionParams(domain.getActionParams());
        po.setIsVisible(domain.getIsVisible());
        po.setIsEnabled(domain.getIsEnabled());
        po.setSortOrder(domain.getSortOrder());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        po.setRemark(domain.getRemark());
        po.setConfig(domain.getConfig());
        return po;
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 物理删除自定义 SQL 原样转交（与逻辑删除 deleteByDefinitionId 刻意不同）。 */
    @Override
    public int deletePhysicallyByDefinitionId(String definitionId) {
        return flowButtonConfigMapper.deletePhysicallyByDefinitionId(definitionId);
    }
}
