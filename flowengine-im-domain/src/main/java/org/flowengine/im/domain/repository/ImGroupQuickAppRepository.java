package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImGroupQuickApp;

import java.util.List;
import java.util.Optional;

/**
 * ImGroupQuickApp Repository
 *
 * @author 陈伟华
 */
public interface ImGroupQuickAppRepository {

    /**
     * Find all enabled quick apps by group id.
     *
     * @param groupId the group id
     * @return list of enabled quick apps
     */
    List<ImGroupQuickApp> findByGroupIdAndIsEnabled(String groupId);

    /**
     * Find quick app by id.
     *
     * @param id the app id
     * @return optional containing the quick app
     */
    Optional<ImGroupQuickApp> findById(String id);

    /**
     * Check if a quick app with given groupId and appName exists.
     *
     * @param groupId the group id
     * @param appName the app name
     * @return true if exists
     */
    boolean existsByGroupIdAndAppName(String groupId, String appName);

    /**
     * Save a new quick app.
     *
     * @param app the quick app to save
     * @return the saved quick app
     */
    ImGroupQuickApp save(ImGroupQuickApp app);

    /**
     * Update an existing quick app.
     *
     * @param app the quick app to update
     * @return the updated quick app
     */
    ImGroupQuickApp update(ImGroupQuickApp app);

    /**
     * Delete quick app by id.
     *
     * @param id the app id
     */
    void deleteById(String id);
}
