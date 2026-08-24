package org.flowengine.configuration.infrastructure.configuration.persistence;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.configuration.domain.model.configuration.entity.*;
import org.flowengine.configuration.domain.model.configuration.repository.SystemConfigRepository;
import org.flowengine.configuration.infrastructure.configuration.mapper.*;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 20260328-陈伟华-系统配置仓储实现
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
        systemConfigMapper.insert(config);
        return config;
    }

    @Override
    public Optional<SystemConfig> findById(Long id) {
        SystemConfig config = systemConfigMapper.selectById(id);
        return Optional.ofNullable(config);
    }

    @Override
    public List<SystemConfig> findAll(SystemConfig query) {
        return systemConfigMapper.selectList(null);
    }

    @Override
    public SystemConfig update(SystemConfig config) {
        systemConfigMapper.updateById(config);
        return config;
    }

    @Override
    public boolean deleteById(Long id) {
        systemConfigMapper.deleteById(id);
        return true;
    }

    // ==================== IndexSetting 操作 ====================

    @Override
    public IndexSetting saveIndexSetting(IndexSetting setting) {
        indexSettingMapper.insert(setting);
        return setting;
    }

    @Override
    public List<IndexSetting> findIndexSettings() {
        return indexSettingMapper.selectAll();
    }

    @Override
    public IndexSetting updateIndexSetting(IndexSetting setting) {
        indexSettingMapper.updateById(setting);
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
        personalInformationMapper.insert(info);
        return info;
    }

    @Override
    public Optional<PersonalInformation> findPersonalInfoByUserId(String userId) {
        PersonalInformation info = personalInformationMapper.selectByUserId(userId);
        return Optional.ofNullable(info);
    }

    @Override
    public PersonalInformation updatePersonalInfo(PersonalInformation info) {
        personalInformationMapper.updateById(info);
        return info;
    }

    // ==================== AppIcon 操作 ====================

    @Override
    public AppIcon saveAppIcon(AppIcon icon) {
        appIconMapper.insert(icon);
        return icon;
    }

    @Override
    public List<AppIcon> findAppIcons(AppIcon query) {
        return appIconMapper.selectList(query);
    }

    @Override
    public AppIcon updateAppIcon(AppIcon icon) {
        appIconMapper.updateById(icon);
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
        if (setting.getId() != null) {
            cssSettingMapper.updateById(setting);
        } else {
            cssSettingMapper.insert(setting);
        }
        return setting;
    }

    @Override
    public List<CssSetting> findCssSettings() {
        return cssSettingMapper.selectList(null);
    }

    @Override
    public boolean deleteCssSetting(Long id) {
        cssSettingMapper.deleteById(id);
        return true;
    }
}
