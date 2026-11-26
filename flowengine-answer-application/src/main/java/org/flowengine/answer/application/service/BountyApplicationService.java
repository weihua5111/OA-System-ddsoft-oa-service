package org.flowengine.answer.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.community.service.PointsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 悬赏应用服务（Task 9，设计书 §4.4 悬赏生命周期）。
 * 20261126-chenweihua：只注入 Repository 端口 + PointsService，零 *Mapper（ArchUnit R4）；
 * 事务注解只放本层 public 写方法；入参手写 if + ServiceException。
 *
 * <p>设置悬赏：仅作者本人；deadline 必须晚于当前；一题一悬赏由聚合根 startBounty 守卫
 * （none→active 单向，settled/refunded 后不可再设）；freezeReward 余额不足抛
 * IllegalStateException——本层捕获包装为 ServiceException("积分不足，无法悬赏")，
 * 禁裸抛底层异常；冻结成功才 updateBounty 落库，同事务任一步失败整体回滚。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BountyApplicationService {

    private final QuestionRepository questionRepository;
    private final PointsService pointsService;

    /**
     * 设置悬赏：校验作者与截止时间→startBounty（已设过抛）→freezeReward 冻结→updateBounty。
     * 全程同事务，冻结失败包装抛出后整体回滚，不残留半截悬赏状态。
     */
    @Transactional(rollbackFor = Exception.class)
    public void setBounty(Long qid, int points, LocalDateTime deadline, Long userId, String userName) {
        if (qid == null) {
            throw new ServiceException("问题ID不能为空");
        }
        QaQuestion q = questionRepository.selectById(qid);
        if (q == null) {
            throw new ServiceException("问题不存在或已删除");
        }
        // 悬赏积分归属提问者，管理员也不可代设（与采纳同口径），故不走 assertEditableBy 的 admin 放行
        if (q.getAuthorId() == null || !q.getAuthorId().equals(userId)) {
            throw new ServiceException("仅提问者可设置悬赏");
        }
        if (deadline == null) {
            throw new ServiceException("悬赏截止时间不能为空");
        }
        if (!deadline.isAfter(LocalDateTime.now())) {
            throw new ServiceException("悬赏截止时间必须晚于当前时间");
        }
        // 聚合根守卫：一题一悬赏（非 none 抛"该问题已设置过悬赏"）、points<=0 抛
        q.startBounty(points, deadline);
        try {
            pointsService.freezeReward(userId, qid, points, userName);
        } catch (IllegalStateException e) {
            // 裁决：禁裸抛底层异常——余额不足统一包装为业务异常
            throw new ServiceException("积分不足，无法悬赏");
        }
        questionRepository.updateBounty(q);
    }
}
