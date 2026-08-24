package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImAutoReplyExpandSetting;

import java.util.List;
import java.util.Optional;

/**
 * ImAutoReplyExpandSetting Repository Interface
 *
 * @author ChenWeihua
 */
public interface ImAutoReplyExpandSettingRepository {

    /**
     * Find all enabled settings for an assistant, ordered by priority desc.
     *
     * @param assistantId the assistant id
     * @return list of enabled settings
     */
    List<ImAutoReplyExpandSetting> findEnabledByAssistantId(String assistantId);

    /**
     * Find all enabled settings for all assistants, ordered by priority desc.
     *
     * @return list of all enabled settings
     */
    List<ImAutoReplyExpandSetting> findAllEnabled();

    /**
     * Find by setting id.
     *
     * @param settingId the setting id
     * @return optional containing the setting
     */
    Optional<ImAutoReplyExpandSetting> findById(String settingId);

    /**
     * Find all settings by creator.
     *
     * @param createBy the creator
     * @return list of settings
     */
    List<ImAutoReplyExpandSetting> findByCreateBy(String createBy);

    /**
     * Find all settings.
     *
     * @return list of all settings
     */
    List<ImAutoReplyExpandSetting> findAll();

    /**
     * Save a new setting.
     *
     * @param setting the setting to save
     * @return the saved setting
     */
    ImAutoReplyExpandSetting save(ImAutoReplyExpandSetting setting);

    /**
     * Update an existing setting.
     *
     * @param setting the setting to update
     * @return the updated setting
     */
    ImAutoReplyExpandSetting update(ImAutoReplyExpandSetting setting);

    /**
     * Delete by setting id.
     *
     * @param settingId the setting id
     */
    void deleteById(String settingId);

    /**
     * Increment match count for a setting.
     *
     * @param settingId the setting id
     */
    void incrementMatchCount(String settingId);

    /**
     * Enable a setting.
     *
     * @param settingId the setting id
     */
    void enable(String settingId);

    /**
     * Disable a setting.
     *
     * @param settingId the setting id
     */
    void disable(String settingId);

    /**
     * Update priority for a setting.
     *
     * @param settingId the setting id
     * @param priority the new priority
     */
    void updatePriority(String settingId, Integer priority);
}
