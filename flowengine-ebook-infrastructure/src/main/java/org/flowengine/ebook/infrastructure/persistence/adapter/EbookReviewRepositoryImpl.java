package org.flowengine.ebook.infrastructure.persistence.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.ebook.domain.model.ebook.aggregate.EbookReview;
import org.flowengine.ebook.domain.repository.EbookReviewRepository;
import org.flowengine.ebook.infrastructure.persistence.converter.EbookConverter;
import org.flowengine.ebook.infrastructure.persistence.mapper.EbookReviewMapper;
import org.flowengine.ebook.infrastructure.persistence.po.EbookReviewPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 书评仓储实现
 */
@Repository
@RequiredArgsConstructor
public class EbookReviewRepositoryImpl implements EbookReviewRepository {

    private final EbookReviewMapper reviewMapper;

    @Override
    public Optional<EbookReview> findById(String id) {
        EbookReviewPO po = reviewMapper.selectById(Long.parseLong(id));
        if (po == null) {
            return Optional.empty();
        }
        return Optional.of(EbookConverter.toDomain(po));
    }

    @Override
    public EbookReview save(EbookReview aggregate) {
        EbookReviewPO po = EbookConverter.toPO(aggregate);
        if (aggregate.isNew()) {
            reviewMapper.insert(po);
        } else {
            reviewMapper.updateById(po);
        }
        return aggregate;
    }

    @Override
    public void deleteById(String id) {
        reviewMapper.deleteById(Long.parseLong(id));
    }

    @Override
    public boolean existsById(String id) {
        return reviewMapper.selectById(Long.parseLong(id)) != null;
    }

    @Override
    public List<EbookReview> findAll() {
        return reviewMapper.selectList(
                new LambdaQueryWrapper<EbookReviewPO>()
                        .eq(EbookReviewPO::getDelFlag, 0)
                        .orderByDesc(EbookReviewPO::getCreateTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public long count() {
        return reviewMapper.selectCount(
                new LambdaQueryWrapper<EbookReviewPO>()
                        .eq(EbookReviewPO::getDelFlag, 0)
        );
    }

    @Override
    public List<EbookReview> findByBookId(String bookId) {
        return reviewMapper.selectList(
                new LambdaQueryWrapper<EbookReviewPO>()
                        .eq(EbookReviewPO::getBookId, bookId)
                        .eq(EbookReviewPO::getDelFlag, 0)
                        .orderByDesc(EbookReviewPO::getCreateTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public List<EbookReview> findByUserId(String userId) {
        return reviewMapper.selectList(
                new LambdaQueryWrapper<EbookReviewPO>()
                        .eq(EbookReviewPO::getUserId, userId)
                        .eq(EbookReviewPO::getDelFlag, 0)
                        .orderByDesc(EbookReviewPO::getCreateTime)
        ).stream().map(EbookConverter::toDomain).toList();
    }

    @Override
    public Long countByBookId(String bookId) {
        return reviewMapper.selectCount(
                new LambdaQueryWrapper<EbookReviewPO>()
                        .eq(EbookReviewPO::getBookId, bookId)
                        .eq(EbookReviewPO::getDelFlag, 0)
        );
    }

    @Override
    public Double getAverageRating(String bookId) {
        List<EbookReviewPO> reviews = reviewMapper.selectList(
                new LambdaQueryWrapper<EbookReviewPO>()
                        .eq(EbookReviewPO::getBookId, bookId)
                        .eq(EbookReviewPO::getDelFlag, 0)
                        .select(EbookReviewPO::getRating)
        );
        if (reviews.isEmpty()) {
            return 0.0;
        }
        double sum = reviews.stream().mapToInt(EbookReviewPO::getRating).sum();
        return sum / reviews.size();
    }
}