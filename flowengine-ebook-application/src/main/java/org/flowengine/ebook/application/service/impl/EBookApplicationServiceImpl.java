package org.flowengine.ebook.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.ebook.application.dto.*;
import org.flowengine.ebook.application.service.EBookApplicationService;
import org.flowengine.ebook.domain.model.ebook.aggregate.*;
import org.flowengine.ebook.domain.repository.EbookRepository;
import org.flowengine.ebook.domain.repository.EbookReviewRepository;
import org.flowengine.ebook.domain.service.EBookDomainService;
import org.flowengine.ebook.domain.service.EBookReadDomainService;
import org.flowengine.ebook.infrastructure.persistence.mapper.EbookMapper;
import org.flowengine.ebook.infrastructure.persistence.po.EbookPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 电子书应用服务实现
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EBookApplicationServiceImpl implements EBookApplicationService {

    private final EbookRepository eBookRepository;
    private final EbookReviewRepository reviewRepository;
    private final EBookDomainService domainService;
    private final EBookReadDomainService readDomainService;
    private final EbookMapper eBookMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<EBookDetailVO> create(EBookRequestDTO request) {
        Ebook eBook = new Ebook(request.getTitle(), request.getCategoryId());
        eBook.setSubTitle(request.getSubTitle());
        eBook.setCoverPath(request.getCoverPath());
        eBook.setModuleId(request.getModuleId());
        eBook.setColumnId(request.getColumnId());
        eBook.setDescription(request.getDescription());
        eBook.setUrl(request.getUrl());
        eBook.setPublicFlag(request.getPublicFlag());

        eBookRepository.save(eBook);
        log.info("创建电子书成功: {}", eBook.getId());

        return R.ok(toDetailVO(eBook));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<EBookDetailVO> update(EBookRequestDTO request) {
        Ebook eBook = eBookRepository.findById(request.getId())
                .orElseThrow(() -> new IllegalArgumentException("电子书不存在"));

        eBook.setTitle(request.getTitle());
        eBook.setSubTitle(request.getSubTitle());
        eBook.setCoverPath(request.getCoverPath());
        eBook.setModuleId(request.getModuleId());
        eBook.setColumnId(request.getColumnId());
        eBook.setCategoryId(request.getCategoryId());
        eBook.setDescription(request.getDescription());
        eBook.setUrl(request.getUrl());
        eBook.setPublicFlag(request.getPublicFlag());

        eBookRepository.save(eBook);
        log.info("更新电子书成功: {}", eBook.getId());

        return R.ok(toDetailVO(eBook));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> delete(String id) {
        eBookRepository.deleteById(id);
        log.info("删除电子书成功: {}", id);
        return R.ok();
    }

    @Override
    public R<EBookDetailVO> getDetail(String id) {
        Ebook eBook = eBookRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("电子书不存在"));
        return R.ok(toDetailVO(eBook));
    }

    @Override
    public R<List<EBookDetailVO>> queryPage(EBookQueryDTO query) {
        LambdaQueryWrapper<EbookPO> wrapper = new LambdaQueryWrapper<>();
        if (query.getTitle() != null && !query.getTitle().isEmpty()) {
            wrapper.like(EbookPO::getTitle, query.getTitle());
        }
        if (query.getCategoryId() != null) {
            wrapper.eq(EbookPO::getCategoryId, query.getCategoryId());
        }
        if (query.getColumnId() != null) {
            wrapper.eq(EbookPO::getColumnId, query.getColumnId());
        }
        if (query.getPublicFlag() != null) {
            wrapper.eq(EbookPO::getPublicFlag, query.getPublicFlag());
        }
        wrapper.eq(EbookPO::getDelFlag, 0).orderByDesc(EbookPO::getCreateTime);

        IPage<EbookPO> page = eBookMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()), wrapper);

        List<EBookDetailVO> list = page.getRecords().stream()
                .map(po -> {
                    Ebook eBook = new Ebook();
                    eBook.setId(Long.parseLong(po.getId()));
                    eBook.setTitle(po.getTitle());
                    eBook.setSubTitle(po.getSubTitle());
                    eBook.setCoverPath(po.getCoverPath());
                    eBook.setColumnId(po.getColumnId());
                    eBook.setCategoryId(po.getCategoryId());
                    eBook.setDescription(po.getDescription());
                    eBook.setUrl(po.getUrl());
                    eBook.setReadCount(po.getReadCount());
                    eBook.setPublicFlag(po.getPublicFlag());
                    eBook.setCreateTime(po.getCreateTime());
                    return toDetailVO(eBook);
                })
                .toList();

        return R.ok(list);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> publish(String id) {
        domainService.publishEBook(id, "SYSTEM");
        return R.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> unpublish(String id) {
        domainService.unpublishEBook(id, "SYSTEM");
        return R.ok();
    }

    @Override
    public R<List<EBookDetailVO>> search(String keyword) {
        List<Ebook> books = domainService.searchEBooks(keyword);
        return R.ok(books.stream().map(this::toDetailVO).toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> recordRead(String bookId) {
        String userId = "current_user";
        readDomainService.recordRead(bookId, userId);
        return R.ok();
    }

    @Override
    public R<List<EBookDetailVO>> getReadHistory(String userId) {
        var reads = readDomainService.getUserReadHistory(userId);
        return R.ok(reads.stream()
                .map(r -> eBookRepository.findById(r.getBookId()).orElse(null))
                .filter(java.util.Objects::nonNull)
                .map(this::toDetailVO)
                .toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<ReviewVO> submitReview(ReviewRequestDTO request) {
        EbookReview review = new EbookReview(
                request.getBookId(),
                "current_user",
                request.getRating(),
                request.getContent()
        );
        review.setAnonymous(request.getAnonymous());
        reviewRepository.save(review);

        ReviewVO vo = new ReviewVO();
        if (review.getId() != null) {
            vo.setId(review.getId().toString());
        }
        vo.setBookId(review.getBookId());
        vo.setRating(review.getRating());
        vo.setContent(review.getContent());
        vo.setAnonymous(review.getAnonymous());
        vo.setCreateTime(review.getCreateTime());

        return R.ok(vo);
    }

    @Override
    public R<List<ReviewVO>> getReviews(String bookId) {
        List<EbookReview> reviews = reviewRepository.findByBookId(bookId);
        return R.ok(reviews.stream().map(this::toReviewVO).toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> likeReview(String reviewId) {
        reviewRepository.findById(reviewId).ifPresent(review -> {
            review.incrementLikeCount();
            reviewRepository.save(review);
        });
        return R.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> unlikeReview(String reviewId) {
        reviewRepository.findById(reviewId).ifPresent(review -> {
            review.decrementLikeCount();
            reviewRepository.save(review);
        });
        return R.ok();
    }

    private EBookDetailVO toDetailVO(Ebook eBook) {
        EBookDetailVO vo = new EBookDetailVO();
        if (eBook.getId() != null) {
            vo.setId(eBook.getId().toString());
        }
        vo.setTitle(eBook.getTitle());
        vo.setSubTitle(eBook.getSubTitle());
        vo.setCoverPath(eBook.getCoverPath());
        vo.setModuleId(eBook.getModuleId());
        vo.setColumnId(eBook.getColumnId());
        vo.setCategoryId(eBook.getCategoryId());
        vo.setDescription(eBook.getDescription());
        vo.setUrl(eBook.getUrl());
        vo.setReadCount(eBook.getReadCount());
        vo.setPublicFlag(eBook.getPublicFlag());
        vo.setCreateTime(eBook.getCreateTime());
        vo.setFiles(eBook.getFiles().stream().map(this::toFileVO).toList());
        if (eBook.getId() != null) {
            vo.setAverageRating(reviewRepository.getAverageRating(eBook.getId().toString()));
            vo.setReviewCount(reviewRepository.countByBookId(eBook.getId().toString()));
        }
        return vo;
    }

    private EBookFileVO toFileVO(EbookFile file) {
        EBookFileVO vo = new EBookFileVO();
        if (file.getId() != null) {
            vo.setId(file.getId().toString());
        }
        vo.setFileName(file.getFileName());
        vo.setFilePath(file.getFilePath());
        vo.setFileSize(file.getFileSize());
        vo.setFileType(file.getFileType());
        vo.setSortOrder(file.getSortOrder());
        return vo;
    }

    private ReviewVO toReviewVO(EbookReview review) {
        ReviewVO vo = new ReviewVO();
        if (review.getId() != null) {
            vo.setId(review.getId().toString());
        }
        vo.setBookId(review.getBookId());
        vo.setUserId(review.getUserId());
        vo.setUserName(review.getUserName());
        vo.setRating(review.getRating());
        vo.setContent(review.getContent());
        vo.setLikeCount(review.getLikeCount());
        vo.setAnonymous(review.getAnonymous());
        vo.setCreateTime(review.getCreateTime());
        return vo;
    }
}