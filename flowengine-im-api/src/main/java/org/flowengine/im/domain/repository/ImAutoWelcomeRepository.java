package org.flowengine.im.domain.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.im.domain.model.aggregate.ImAutoWelcome;

import java.util.List;
import java.util.Optional;

/**
 * ImAutoWelcomeRepository - Welcome Message Repository Interface
 *
 * @author 陈伟华
 */
public interface ImAutoWelcomeRepository {

    /**
     * Save welcome message configuration
     */
    ImAutoWelcome save(ImAutoWelcome welcome);

    /**
     * Find welcome message by ID
     */
    Optional<ImAutoWelcome> findById(String welcomeId);

    /**
     * Find all enabled welcome messages
     */
    List<ImAutoWelcome> findAllEnabled();

    /**
     * Find enabled welcome messages by trigger type
     */
    List<ImAutoWelcome> findByTriggerType(String triggerType);

    /**
     * Delete welcome message by ID (soft delete)
     */
    void deleteById(String welcomeId);

    /**
     * Page query for welcome messages
     */
    IPage<ImAutoWelcome> pageQuery(Page<ImAutoWelcome> page);

    /**
     * Update welcome message
     */
    ImAutoWelcome update(ImAutoWelcome welcome);
}
