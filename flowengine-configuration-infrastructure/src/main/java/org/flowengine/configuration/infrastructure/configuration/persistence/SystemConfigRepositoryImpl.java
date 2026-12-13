package org.flowengine.configuration.infrastructure.configuration.persistence;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.configuration.domain.model.configuration.entity.*;
import org.flowengine.configuration.domain.model.configuration.repository.SystemConfigRepository;
import org.flowengine.configuration.infrastructure.configuration.mapper.*;
import org.flowengine.configuration.infrastructure.configuration.persistence.converter.AppIconConverter;
import org.flowengine.configuration.infrastructure.configuration.persistence.converter.CssSettingConverter;
import org.flowengine.configuration.infrastructure.configuration.persistence.converter.IndexSettingConverter;
import org.flowengine.configuration.infrastructure.configuration.persistence.converter.PersonalInformationConverter;
import org.flowengine.configuration.infrastructure.configuration.persistence.converter.SystemConfigConverter;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 系统配置仓储实现
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class SystemConfigRepositoryImpl implements SystemConfigRepository {

    private final SystemConfigMapper systemConfigMapper;
    private final IndexSettingMapper indexSettingMapper;
    private final PersonalInformationMapper personalInformationMapper;
    private final AppIconMapper appIconMapper;
    private final CssSettingMapper cssSettingMapper;

    // ==================== SystemConfig 操作 ====================

    @Override
    public SystemConfig save(SystemConfig config) {
        SystemConfigPO po = SystemConfigConverter.toPO(config);
        systemConfigMapper.insert(po);
        // 主键回填与审计填充原先直接作用于实体实例，重挂钩 PO 后逐字段回填保持「save 后即读」语义
        SystemConfigConverter.copyBackToDomain(po, config);
        return config;
    }

    @Override
    public Optional<SystemConfig> findById(Long id) {
        SystemConfig config = SystemConfigConverter.toDomain(systemConfigMapper.selectById(id));
        return Optional.ofNullable(config);
    }

    @Override
    public List<SystemConfig> findAll(SystemConfig query) {
        return SystemConfigConverter.toDomainList(systemConfigMapper.selectList(null));
    }

    @Override
    public int update(SystemConfig config) {
        SystemConfigPO po = SystemConfigConverter.toPO(config);
        int rows = systemConfigMapper.updateById(po);
        SystemConfigConverter.copyBackToDomain(po, config);
        return rows;
    }

    @Override
    public boolean deleteById(Long id) {
        systemConfigMapper.deleteById(id);
        return true;
    }

    // ==================== IndexSetting 操作 ====================

    @Override
    public IndexSetting saveIndexSetting(IndexSetting setting) {
        IndexSettingPO po = IndexSettingConverter.toPO(setting);
        indexSettingMapper.insert(po);
        IndexSettingConverter.copyBackToDomain(po, setting);
        return setting;
    }

    @Override
    public List<IndexSetting> findIndexSettings() {
        return indexSettingMapper.selectAll();
    }

    @Override
    public IndexSetting updateIndexSetting(IndexSetting setting) {
        IndexSettingPO po = IndexSettingConverter.toPO(setting);
        indexSettingMapper.updateById(po);
        IndexSettingConverter.copyBackToDomain(po, setting);
        return setting;
    }

    @Override
    public boolean deleteIndexSetting(Long id) {
        indexSettingMapper.deleteById(id);
        return true;
    }

    // ==================== PersonalInformation 操作 ====================

    @Override
    public PersonalInformation savePersonalInfo(PersonalInformation info) {
        PersonalInformationPO po = PersonalInformationConverter.toPO(info);
        personalInformationMapper.insert(po);
        PersonalInformationConverter.copyBackToDomain(po, info);
        return info;
    }

    @Override
    public Optional<PersonalInformation> findPersonalInfoByUserId(String userId) {
        PersonalInformation info = personalInformationMapper.selectByUserId(userId);
        return Optional.ofNullable(info);
    }

    @Override
    public PersonalInformation updatePersonalInfo(PersonalInformation info) {
        PersonalInformationPO po = PersonalInformationConverter.toPO(info);
        personalInformationMapper.updateById(po);
        PersonalInformationConverter.copyBackToDomain(po, info);
        return info;
    }

    // ==================== AppIcon 操作 ====================

    @Override
    public AppIcon saveAppIcon(AppIcon icon) {
        AppIconPO po = AppIconConverter.toPO(icon);
        appIconMapper.insert(po);
        AppIconConverter.copyBackToDomain(po, icon);
        return icon;
    }

    @Override
    public List<AppIcon> findAppIcons(AppIcon query) {
        return appIconMapper.selectList(query);
    }

    @Override
    public AppIcon updateAppIcon(AppIcon icon) {
        AppIconPO po = AppIconConverter.toPO(icon);
        appIconMapper.updateById(po);
        AppIconConverter.copyBackToDomain(po, icon);
        return icon;
    }

    @Override
    public boolean deleteAppIcon(Long id) {
        appIconMapper.deleteById(id);
        return true;
    }

    // ==================== CssSetting（自定义皮肤）操作 ====================

    @Override
    public CssSetting saveCssSetting(CssSetting setting) {
        CssSettingPO po = CssSettingConverter.toPO(setting);
        if (setting.getId() != null) {
            cssSettingMapper.updateById(po);
        } else {
            cssSettingMapper.insert(po);
        }
        CssSettingConverter.copyBackToDomain(po, setting);
        return setting;
    }

    @Override
    public List<CssSetting> findCssSettings() {
        return CssSettingConverter.toDomainList(cssSettingMapper.selectList(null));
    }

    @Override
    public boolean deleteCssSetting(Long id) {
        cssSettingMapper.deleteById(id);
        return true;
    }
}
