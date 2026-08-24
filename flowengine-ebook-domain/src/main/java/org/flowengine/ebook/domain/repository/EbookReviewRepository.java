package org.flowengine.ebook.domain.repository;

import org.flowengine.domain.port.IRepository;
import org.flowengine.ebook.domain.model.ebook.aggregate.EbookReview;

import java.util.List;

/**
 * 书评仓储接口
 */
public interface EbookReviewRepository extends IRepository<EbookReview, String> {

    List<EbookReview> findByBookId(String bookId);

    List<EbookReview> findByUserId(String userId);

    Long countByBookId(String bookId);

    Double getAverageRating(String bookId);
}