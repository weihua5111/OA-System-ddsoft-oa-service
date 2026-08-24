package org.flowengine.configuration.domain.model.configuration.repository;

import org.flowengine.configuration.domain.model.configuration.entity.*;
import java.util.List;
import java.util.Optional;

/**
 * 20260328-陈伟华-系统配置仓储接口
 */
public interface SystemConfigRepository {

    // ==================== SystemConfig 操作 ====================

    /**
     * 保存系统配置
     */
    SystemConfig save(SystemConfig config);

    /**
     * 根据ID查询系统配置
     */
    Optional<SystemConfig> findById(Long id);

    /**
     * 查询系统配置列表
     */
    List<SystemConfig> findAll(SystemConfig query);

    /**
     * 更新系统配置
     */
    SystemConfig update(SystemConfig config);

    /**
     * 删除系统配置
     */
    boolean deleteById(Long id);

    // ==================== IndexSetting 操作 ====================

    /**
     * 保存首页设置
     */
    IndexSetting saveIndexSetting(IndexSetting setting);

    /**
     * 查询首页设置列表
     */
    List<IndexSetting> findIndexSettings();

    /**
     * 更新首页设置
     */
    IndexSetting updateIndexSetting(IndexSetting setting);

    /**
     * 删除首页设置
     */
    boolean deleteIndexSetting(Long id);

    // ==================== PersonalInformation 操作 ====================

    /**
     * 保存个人信息
     */
    PersonalInformation savePersonalInfo(PersonalInformation info);

    /**
     * 根据用户ID查询个人信息
     */
    Optional<PersonalInformation> findPersonalInfoByUserId(String userId);

    /**
     * 更新个人信息
     */
    PersonalInformation updatePersonalInfo(PersonalInformation info);

    // ==================== AppIcon 操作 ====================

    /**
     * 保存应用图标
     */
    AppIcon saveAppIcon(AppIcon icon);

    /**
     * 查询应用图标列表
     */
    List<AppIcon> findAppIcons(AppIcon query);

    /**
     * 更新应用图标
     */
    AppIcon updateAppIcon(AppIcon icon);

    /**
     * 删除应用图标
     */
    boolean deleteAppIcon(Long id);

    // ==================== CssSetting（自定义皮肤）操作 ====================

    /**
     * 保存自定义皮肤（新增或更新）
     */
    CssSetting saveCssSetting(CssSetting setting);

    /**
     * 查询自定义皮肤列表
     */
    List<CssSetting> findCssSettings();

    /**
     * 删除自定义皮肤
     */
    boolean deleteCssSetting(Long id);
}
