package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImAutoReplySetting;

import java.util.List;
import java.util.Optional;

/**
 * ImAutoReplySetting Repository
 *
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
     * Find open auto reply settings by creator, ordered by priority ascending.
     *
     * <p>20261212 R6-7：自 ImAutoReplyApplicationService.loadRules 的 Mapper 直连
     * 原样平移。与 {@link #findByCreatorAndIsOpen(String)} 口径刻意不同：
     * 不过滤 del_flag、priority 升序（匹配服务按列表顺序取首个命中），两者不可互换。</p>
     *
     * @param creator the creator
     * @return list of open auto reply settings ordered by priority ascending
     */
    List<ImAutoReplySetting> findOpenByCreatorOrderByPriorityAsc(String creator);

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
