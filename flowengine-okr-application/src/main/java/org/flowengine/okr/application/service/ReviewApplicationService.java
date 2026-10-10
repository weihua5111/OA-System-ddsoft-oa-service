package org.flowengine.okr.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrReview;
import org.flowengine.okr.domain.repository.FeOkrReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 复盘应用服务（方案 §4 M11，5 项：四维复盘、提交、学习库分享、检索、下季度改进追踪）。
 *
 * <p>20261010-chenweihua：复盘的四个维度（做得好 / 不足 / 学到的 / 下季度改进）
 * 在库里是四列而非一个长文本，因为学习库的检索要按维度进行。
 * 「哪些团队在『不足』里都写了跨部门协作不畅」这类问题，全文模糊匹配答不好。
 *
 * <p><b>草稿与提交分开</b>：复盘写作是渐进的，允许边写边存；
 * 但「提交」是一个承诺——提交后进入学习库、可被引用，因此提交时校验四维齐全，
 * 且提交后不再允许退回草稿态（防止已引用的复盘被悄悄改空）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReviewApplicationService {

    /** 学习库默认返回条数 */
    private static final int DEFAULT_LIBRARY_LIMIT = 20;
    /** 学习库条数上限，防前端传超大值把整库拉进内存 */
    private static final int MAX_LIBRARY_LIMIT = 200;

    private final FeOkrReviewRepository reviewRepository;

    /**
     * 保存草稿（新建或更新）。
     *
     * <p>20261010-chenweihua：id 为空则新建，否则更新。已提交的复盘不允许退回草稿——
     * 它可能已被别处引用，退稿会让引用方凭空指向一份「不存在」的复盘。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveDraft(FeOkrReview review) {
        if (review == null) {
            throw new ServiceException("复盘信息不能为空");
        }
        if (!StringUtils.hasText(review.getTitle())) {
            throw new ServiceException("复盘标题不能为空");
        }

        if (review.getId() == null) {
            review.setStatus("draft");
            review.setIsShared("0");
            review.setDelFlag("0");
            review.setCreateTime(LocalDateTime.now());
            return reviewRepository.insert(review);
        }

        FeOkrReview exist = requireExists(review.getId());
        if ("submitted".equals(exist.getStatus())) {
            throw new ServiceException("复盘已提交，不能再改回草稿");
        }
        exist.setTitle(review.getTitle());
        exist.setSummary(review.getSummary());
        exist.setGoodPoints(review.getGoodPoints());
        exist.setBadPoints(review.getBadPoints());
        exist.setLearnings(review.getLearnings());
        exist.setNextActions(review.getNextActions());
        exist.setObjectiveId(review.getObjectiveId());
        exist.setOwnerId(review.getOwnerId());
        exist.setDeptId(review.getDeptId());
        reviewRepository.update(exist);
        return exist.getId();
    }

    /**
     * 提交复盘。
     *
     * <p>20261010-chenweihua：四个维度全部必填。缺「不足」的复盘对组织毫无价值——
     * 复盘的产出恰恰是「哪里没做好」以及「下季度怎么改」，
     * 只写成绩的那叫汇报，不叫复盘。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submit(FeOkrReview review) {
        if (review == null) {
            throw new ServiceException("复盘信息不能为空");
        }
        if (!StringUtils.hasText(review.getTitle())) {
            throw new ServiceException("复盘标题不能为空");
        }
        if (!StringUtils.hasText(review.getGoodPoints())) {
            throw new ServiceException("复盘必须填写「做得好」的内容");
        }
        if (!StringUtils.hasText(review.getBadPoints())) {
            throw new ServiceException("复盘必须填写「不足」的内容");
        }
        if (!StringUtils.hasText(review.getLearnings())) {
            throw new ServiceException("复盘必须填写「学到的」内容");
        }
        if (!StringUtils.hasText(review.getNextActions())) {
            throw new ServiceException("复盘必须填写「下季度改进动作」");
        }

        review.setStatus("submitted");
        // 默认不入学习库：分享到全公司是显式决策，不能由提交动作顺带完成
        if (!StringUtils.hasText(review.getIsShared())) {
            review.setIsShared("0");
        }
        review.setDelFlag("0");
        if (review.getCreateTime() == null) {
            review.setCreateTime(LocalDateTime.now());
        }

        if (review.getId() == null) {
            return reviewRepository.insert(review);
        }
        FeOkrReview exist = requireExists(review.getId());
        exist.setTitle(review.getTitle());
        exist.setSummary(review.getSummary());
        exist.setGoodPoints(review.getGoodPoints());
        exist.setBadPoints(review.getBadPoints());
        exist.setLearnings(review.getLearnings());
        exist.setNextActions(review.getNextActions());
        exist.setObjectiveId(review.getObjectiveId());
        exist.setOwnerId(review.getOwnerId());
        exist.setDeptId(review.getDeptId());
        exist.setStatus("submitted");
        exist.setIsShared(review.getIsShared());
        reviewRepository.update(exist);
        return exist.getId();
    }

    /** 分享/取消分享到学习库 */
    @Transactional(rollbackFor = Exception.class)
    public void share(Long reviewId, boolean shared) {
        FeOkrReview exist = requireExists(reviewId);
        if (shared && !"submitted".equals(exist.getStatus())) {
            throw new ServiceException("复盘尚未提交，不能分享到学习库");
        }
        exist.setIsShared(shared ? "1" : "0");
        reviewRepository.update(exist);
    }

    /** 查详情 */
    public FeOkrReview detail(Long id) {
        return requireExists(id);
    }

    /** 查某周期的复盘 */
    public List<FeOkrReview> listByCycle(Long cycleId) {
        if (cycleId == null) {
            throw new ServiceException("周期 id 不能为空");
        }
        return reviewRepository.selectByCycleId(cycleId);
    }

    /**
     * 学习库（全公司可见的已提交复盘）。
     *
     * <p>20261010-chenweihua：limit 非法时回落默认值而不是抛异常——
     * 学习库是看板上的一个卡片，不该因为一个查询参数写错就整页报错。
     */
    public List<FeOkrReview> library(int limit) {
        int safeLimit = limit <= 0 ? DEFAULT_LIBRARY_LIMIT : Math.min(limit, MAX_LIBRARY_LIMIT);
        return reviewRepository.selectShared(safeLimit);
    }

    /** 分页查复盘 */
    public PageResult<FeOkrReview> page(int pageNum, int pageSize, Long cycleId, Long deptId, String status) {
        return reviewRepository.selectPage(pageNum, pageSize, cycleId, deptId, status);
    }

    /** 逻辑删除 */
    @Transactional(rollbackFor = Exception.class)
    public void remove(Long id) {
        requireExists(id);
        reviewRepository.deleteById(id);
    }

    private FeOkrReview requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("复盘 id 不能为空");
        }
        FeOkrReview exist = reviewRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException("复盘记录不存在或已删除");
        }
        return exist;
    }
}
