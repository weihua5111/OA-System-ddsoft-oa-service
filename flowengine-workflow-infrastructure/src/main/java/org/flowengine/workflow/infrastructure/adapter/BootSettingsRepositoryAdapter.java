package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.BootSettings;
import org.flowengine.workflow.domain.repository.BootSettingsRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.BootSettingsMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.BootSettingsPO;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 引导配置仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class BootSettingsRepositoryAdapter implements BootSettingsRepository {

    private final BootSettingsMapper bootSettingsMapper;

    @Override
    public Optional<BootSettings> findByDefinitionId(String definitionId) {
        BootSettingsPO po = bootSettingsMapper.selectByFlowId(definitionId);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public BootSettings save(BootSettings bootSettings) {
        BootSettingsPO po = convertToPO(bootSettings);
        bootSettingsMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public BootSettings update(BootSettings bootSettings) {
        BootSettingsPO po = convertToPO(bootSettings);
        bootSettingsMapper.updateById(po);
        return convertToDomain(po);
    }

    @Override
    public void deleteById(Long id) {
        bootSettingsMapper.deleteById(id);
    }

    /**
     * 将领域模型转换为持久化模型
     * @param bootSettings 领域模型
     * @return 持久化模型
     */
    private BootSettingsPO convertToPO(BootSettings bootSettings) {
        if (bootSettings == null) {
            return null;
        }
        
        BootSettingsPO po = new BootSettingsPO();
        po.setId(bootSettings.getId());
        po.setDefinitionId(bootSettings.getDefinitionId());
        po.setBootCreateStatus(bootSettings.getBootCreateStatus());
        po.setTraditionCreateStatus(bootSettings.getTraditionCreateStatus());
        po.setBootCreateValue(bootSettings.getBootCreateValue());
        po.setTraditionCreateValue(bootSettings.getTraditionCreateValue());
        po.setCss(bootSettings.getCss());
        po.setTabCss(bootSettings.getTabCss());
        po.setTitle(bootSettings.getTitle());
        po.setContent(bootSettings.getContent());
        po.setBackgroundPicture(bootSettings.getBackgroundPicture());
        po.setHeadSetting(bootSettings.getHeadSetting());
        po.setTabSetting(bootSettings.getTabSetting());
        po.setRightSetting(bootSettings.getRightSetting());
        po.setCreateBy(bootSettings.getCreateBy());
        po.setCreateTime(bootSettings.getCreateTime());
        po.setUpdateBy(bootSettings.getUpdateBy());
        po.setUpdateTime(bootSettings.getUpdateTime());
        
        return po;
    }

    /**
     * 将持久化模型转换为领域模型
     * @param po 持久化模型
     * @return 领域模型
     */
    private BootSettings convertToDomain(BootSettingsPO po) {
        if (po == null) {
            return null;
        }
        
        return BootSettings.builder()
                .id(po.getId())
                .definitionId(po.getDefinitionId())
                .bootCreateStatus(po.getBootCreateStatus())
                .traditionCreateStatus(po.getTraditionCreateStatus())
                .bootCreateValue(po.getBootCreateValue())
                .traditionCreateValue(po.getTraditionCreateValue())
                .css(po.getCss())
                .tabCss(po.getTabCss())
                .title(po.getTitle())
                .content(po.getContent())
                .backgroundPicture(po.getBackgroundPicture())
                .headSetting(po.getHeadSetting())
                .tabSetting(po.getTabSetting())
                .rightSetting(po.getRightSetting())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .build();
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByDefinitionId(String definitionId) {
        return bootSettingsMapper.deleteByDefinitionId(definitionId);
    }
}
