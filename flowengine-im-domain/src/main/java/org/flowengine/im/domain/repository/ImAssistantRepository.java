package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImAssistantSetting;

import java.util.List;

/**
 * ImAssistantSetting Repository
 *
 * @author 陈伟华
 */
public interface ImAssistantRepository {

    /**
     * Find all assistant settings.
     *
     * @return list of all settings
     */
    List<ImAssistantSetting> findAll();

    /**
     * Find all settings where isOpen is true.
     *
     * @return list of open settings
     */
    List<ImAssistantSetting> findByIsOpen();

    /**
     * Find setting by id.
     *
     * @param id the setting id
     * @return the setting
     */
    ImAssistantSetting findById(String id);

    /**
     * Save a new setting.
     *
     * @param setting the setting to save
     * @return the saved setting
     */
    ImAssistantSetting save(ImAssistantSetting setting);

    /**
     * Update an existing setting.
     *
     * @param setting the setting to update
     * @return the updated setting
     */
    ImAssistantSetting update(ImAssistantSetting setting);

    /**
     * Delete setting by id.
     *
     * @param id the setting id
     */
    void deleteById(String id);
}
