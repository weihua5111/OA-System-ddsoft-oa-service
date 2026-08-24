package org.flowengine.ebook.domain.repository;

import org.flowengine.domain.port.IRepository;
import org.flowengine.ebook.domain.model.ebook.aggregate.EbookRead;

import java.util.List;

/**
 * 阅读记录仓储接口
 */
public interface EbookReadRepository extends IRepository<EbookRead, String> {

    List<EbookRead> findByUserId(String userId);

    List<EbookRead> findByBookId(String bookId);

    EbookRead findByBookIdAndUserId(String bookId, String userId);

    Long countByUserId(String userId);
}