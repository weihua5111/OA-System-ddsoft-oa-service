package org.flowengine.answer.domain.repository;

import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaQuestion;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 问题仓储接口。
 * 20261126-chenweihua：实现在 infrastructure.repository.impl（Task 4）。
 * update* 方法各自只更新注释所列列，防止整行覆盖把并发计数增量冲掉；
 * incr* 为原子自增（SET x = x + delta），返回影响行数。
 */
public interface QuestionRepository {

    QaQuestion selectById(Long id);

    /**
     * 事务内行锁读取（SELECT ... FOR UPDATE）：采纳/更换采纳的资金路径入口，
     * 串行化并发采纳，防 acceptedAnswerId 判空竞态导致双发积分。必须在事务内调用。
     */
    QaQuestion selectByIdForUpdate(Long id);

    /**
     * 批量取未删除问题：我的收藏页按收藏分页批量回查问题用，禁 N+1（Task 6 消费）。
     * ids 为空时返回空列表；返回顺序不保证，调用方按业务序重排。
     */
    List<QaQuestion> selectByIds(List<Long> ids);

    int insert(QaQuestion q);

    /** 只 set title/content/contentText/categoryId/updateBy/updateTime */
    int updateContent(QaQuestion q);

    /** 只 set acceptedAnswerId/status/bountyStatus/updateTime（采纳/更换采纳） */
    int updateAccepted(QaQuestion q);

    /** 只 set bountyPoints/bountyStatus/bountyDeadline（设置悬赏） */
    int updateBounty(QaQuestion q);

    int closeById(Long id);

    int softDeleteById(Long id);

    int incrViewCount(Long id);

    int incrAnswerCount(Long id, int delta);

    int incrLikeCount(Long id, int delta);

    int incrCollectCount(Long id, int delta);

    /** 置顶/取消置顶，isTop：0 否 / 1 是 */
    int markTop(Long id, String isTop);

    /** 广场分页：tab=latest/hot/bounty/unanswered + 分类/标签/关键词/状态筛选（status 可空，管理端用） */
    PageResult<QaQuestion> page(String tab, Long categoryId, Long tagId, String keyword, String status,
                                int pageNum, int pageSize);

    /** 相似问题推荐：按 title 相似度降序取前 limit（提问防重复） */
    List<QaQuestion> similarByTitle(String title, int limit);

    /** 我的提问分页 */
    PageResult<QaQuestion> pageByAuthor(Long authorId, int pageNum, int pageSize);

    /** 到期未结算悬赏：bounty_status='active' AND bounty_deadline < now */
    List<QaQuestion> selectExpiredBounties(LocalDateTime now, int limit);

    /**
     * 幂等守卫：UPDATE bounty_status='refunded' WHERE id AND bounty_status='active'，
     * 返回影响行数——=1 才允许调 refundReward，防定时任务并发重复退还。
     */
    int refundIfActive(Long id);

    /** 分类下未删除问题数：分类删除保护用（Task 10），>0 禁删 */
    int countByCategory(Long categoryId);
}
