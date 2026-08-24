package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImAutoReplySetting;

import java.util.List;
import java.util.Optional;

/**
 * ImAutoReplySetting Repository
 *
 * @author 陈伟华
 */
public interface ImAutoReplyRepository {

    /**
     * Find all auto reply settings by creator where isOpen is true.
     *
     * @param creator the creator
     * @return list of open auto reply settings
     */
    List<ImAutoReplySetting> findByCreatorAndIsOpen(String creator);

    /**
     * Find auto reply setting by id.
     *
     * @param id the setting id
     * @return optional containing the setting
     */
    Optional<ImAutoReplySetting> findById(String id);

    /**
     * Save a new auto reply setting.
     *
     * @param setting the setting to save
     * @return the saved setting
     */
    ImAutoReplySetting save(ImAutoReplySetting setting);

    /**
     * Update an existing auto reply setting.
     *
     * @param setting the setting to update
     * @return the updated setting
     */
    ImAutoReplySetting update(ImAutoReplySetting setting);

    /**
     * Delete auto reply setting by id.
     *
     * @param id the setting id
     */
    void deleteById(String id);
}
