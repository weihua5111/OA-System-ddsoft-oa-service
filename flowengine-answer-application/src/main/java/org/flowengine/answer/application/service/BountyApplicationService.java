package org.flowengine.answer.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.enums.QuestionStatus;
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
        // 20261127-裁决D：closed/resolved 均拒——已关闭/已解决的问题不允许再冻结积分设赏
        if (!QuestionStatus.OPEN.getCode().equals(q.getStatus())) {
            throw new ServiceException("问题已关闭或已解决，禁止设置悬赏");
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
        // 条件落库抢占（bounty_status 仍为 none 才生效）：并发 setBounty 时后到者影响 0 行，
        // 抛异常令其刚冻结的这笔随事务回滚，防双冻结
        if (questionRepository.updateBounty(q) == 0) {
            throw new ServiceException("该问题已设置过悬赏");
        }
    }

    /**
     * 20261127-裁决C：单题到期退还收进独立事务，消除「认领成功但退还失败→冻结滞留」窗口。
     *
     * <p>为什么必须同事务：若认领（refundIfActive 条件 UPDATE active→refunded）与
     * refundReward 分属两个事务边界，认领提交后 refundReward 失败会使该题状态已是
     * refunded、下轮扫描不再命中，冻结积分永久滞留。收进本事务后，退还失败异常透传，
     * 认领 UPDATE 随事务一并回滚，悬赏回到 active，下轮任务重扫自然重试。
     *
     * <p>幂等守卫：refundIfActive==1 才是本轮认领成功（单条条件 UPDATE 原子抢占），
     * 防定时任务并发/重跑双退；=0 表示已被他轮认领，直接返回 false 且绝不调 refundReward。
     *
     * <p>调用约束：必须由 BountyExpireTask 经 Spring 代理注入调用——this 直调会绕过
     * 代理导致 @Transactional 失效，窗口重新打开。
     *
     * @return true=本轮认领并退还成功；false=未认领到（已被并发退还）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean refundOne(Long questionId, Long askerUserId, int amount, String askerName) {
        if (questionRepository.refundIfActive(questionId) != 1) {
            return false;
        }
        // refundReward 在 debitFromFrozen 影响 0 行时返回 false 不抛异常；若丢弃返回值
        // 直接 return true，认领落 refunded 而积分静默滞留无留痕。false 必须与异常同走
        // 回滚重试路：抛 ServiceException 使认领 UPDATE 随本事务回滚，悬赏回到 active，
        // 下轮任务重扫自然重试。
        if (!pointsService.refundReward(askerUserId, questionId, amount, askerName)) {
            throw new ServiceException("退还冻结积分失败");
        }
        return true;
    }
}
