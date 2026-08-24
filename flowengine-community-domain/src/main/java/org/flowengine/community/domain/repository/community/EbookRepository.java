package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.Ebook;

import java.util.List;
import java.util.Optional;

/**
 * 电子书仓储接口
 */
public interface EbookRepository {

    Optional<Ebook> findById(Long id);

    List<Ebook> findList(String keyword, String categoryId, int pageNo, int pageSize);

    int count(String keyword, String categoryId);

    Ebook save(Ebook ebook);

    void deleteById(Long id);

    void incrementReadCount(Long id);

    void incrementFavoriteCount(Long id);

    void decrementFavoriteCount(Long id);
}
