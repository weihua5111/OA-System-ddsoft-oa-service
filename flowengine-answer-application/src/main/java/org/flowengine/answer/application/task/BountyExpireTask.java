package org.flowengine.answer.application.task;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.application.service.BountyApplicationService;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.service.UserService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261126-悬赏到期退还定时任务（Task 9，仿 FeShareCleanupTask 形态）。
 * 每小时扫描到期未结算悬赏（bounty_status='active' AND bounty_deadline &lt; now），
 * 幂等退还提问者冻结积分。
 *
 * <p>20261127-裁决C：任务方法本身不开大事务（批处理隔离）——每题的认领+退还收进
 * {@link BountyApplicationService#refundOne} 的独立事务：认领 UPDATE 与 refundReward
 * 同生共死，退还失败认领随事务回滚（悬赏回到 active），下轮重扫自然重试，
 * 消除「认领成功但退还失败→冻结滞留」窗口。refundOne 必须经 Spring 代理注入调用，
 * this 直调会绕过代理使 @Transactional 失效——故本类注入的是容器代理 Bean。
 */
@Slf4j
@Component
public class BountyExpireTask {

    private final QuestionRepository questionRepository;
    private final BountyApplicationService bountyApplicationService;
    private final UserService userService;

    /** 单轮批量上限：超出部分留待下轮，避免长事务/长循环拖垮调度线程 */
    private static final int BATCH_LIMIT = 200;

    public BountyExpireTask(QuestionRepository questionRepository,
                            BountyApplicationService bountyApplicationService,
                            UserService userService) {
        this.questionRepository = questionRepository;
        this.bountyApplicationService = bountyApplicationService;
        this.userService = userService;
    }

    /**
     * 20261126-每小时执行：到期未采纳悬赏退还提问者。
     * public 供单测直调（不起调度器）。
     */
    @Scheduled(fixedDelay = 3600000)
    public void expireBounties() {
        try {
            List<QaQuestion> expired = questionRepository.selectExpiredBounties(LocalDateTime.now(), BATCH_LIMIT);
            if (expired.isEmpty()) {
                return;
            }
            log.info("[悬赏到期退还任务] 发现到期悬赏 {} 题", expired.size());

            // 作者姓名循环外一次批量取（禁 N+1）
            List<Long> authorIds = expired.stream().map(QaQuestion::getAuthorId).distinct().toList();
            Map<Long, String> names = userNames(authorIds);

            int refunded = 0;
            for (QaQuestion q : expired) {
                // 单题失败只留痕不中断：每题独立事务（refundOne），失败时认领随事务回滚，
                // 该题仍为 active 下轮重扫重试——批处理隔离而非吞异常，log.error 留痕供排查。
                try {
                    // 经 Spring 代理调用 refundOne（幂等守卫+退还同事务），禁 this 直调
                    int points = q.getBountyPoints() == null ? 0 : q.getBountyPoints();
                    if (bountyApplicationService.refundOne(q.getId(), q.getAuthorId(), points,
                            names.getOrDefault(q.getAuthorId(), ""))) {
                        refunded++;
                    }
                } catch (Exception e) {
                    log.error("[悬赏到期退还任务] 单题退还失败 qid={}, authorId={}", q.getId(), q.getAuthorId(), e);
                }
            }
            log.info("[悬赏到期退还任务] 执行完成: 退还 {} 题 / 扫描 {} 题", refunded, expired.size());
        } catch (Exception e) {
            log.error("[悬赏到期退还任务] 执行失败", e);
        }
    }

    /** 批量姓名（nickName 优先，userName 兜底）：一次 selectListByIds，空集合短路不打库 */
    private Map<Long, String> userNames(List<Long> userIds) {
        Map<Long, String> names = new HashMap<>();
        if (userIds.isEmpty()) {
            return names;
        }
        List<UserDTO> users = userService.selectListByIds(userIds);
        if (users != null) {
            for (UserDTO u : users) {
                names.put(u.getUserId(),
                        StringUtils.hasText(u.getNickName()) ? u.getNickName() : u.getUserName());
            }
        }
        return names;
    }
}
