package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.aggregate.ImMessageSearchHistory;

import java.util.List;

/**
 * ImMessageSearchHistory Repository
 *
 * @author 陈伟华
 */
public interface ImMessageSearchHistoryRepository {

    /**
     * Find hot search keywords.
     *
     * @param limit max results
     * @return list of keyword strings
     */
    List<String> findHotSearchKeywords(int limit);

    /**
     * Find search history by user id.
     *
     * @param userId the user id
     * @return list of search histories
     */
    List<ImMessageSearchHistory> findByUserId(String userId);

    /**
     * Save a new search history.
     *
     * @param history the history to save
     * @return the saved history
     */
    ImMessageSearchHistory save(ImMessageSearchHistory history);

    /**
     * Delete search history by id.
     *
     * @param id the history id
     */
    void deleteById(String id);
}
