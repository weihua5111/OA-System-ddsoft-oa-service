package org.flowengine.domain.repository.vote;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.domain.model.vote.aggregate.Vote;

import java.util.Optional;

/**
 * 投票聚合根仓储接口（DDD 端口）
 * <p>
 * 领域层定义持久化语义；具体实现在 infrastructure 层的 {@code VoteRepositoryAdapter}。
 * <p>
 * 端口契约中不暴露任何 MyBatis-Plus 类型（{@code IPage}/{@code Page}/{@code LambdaQueryWrapper}），
 * 也不暴露 PO；分页一律返回 {@link PageResult}，由适配器完成 PO↔Domain 互转。
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface VoteRepository {

    /**
     * 新增投票
     *
     * @return 写入后回填的主键
     */
    Long insert(Vote vote);

    /**
     * 按主键更新投票
     *
     * @return 是否成功
     */
    boolean updateById(Vote vote);

    /**
     * 按主键删除投票
     *
     * @return 是否成功
     */
    boolean deleteById(Long id);

    /**
     * 按主键查询投票
     */
    Optional<Vote> selectById(Long id);

    /**
     * 分页查询投票（管理端列表）
     */
    PageResult<Vote> selectPage(int pageNo, int pageSize, String title, Integer state, String createUser);

    /**
     * 分页查询我发起的投票
     */
    PageResult<Vote> selectMyCreateVote(int pageNo, int pageSize, String createUser);

    /**
     * 分页查询我参与的投票
     */
    PageResult<Vote> selectMyParticipateVote(int pageNo, int pageSize, Long userId, String submitState);

    /**
     * 统计指定创建人的投票数
     */
    long countByCreateUser(String createUser);

    /**
     * 统计指定状态的投票数
     */
    long countByState(Integer state);

    /**
     * 更新投票状态
     */
    boolean updateVoteState(Long voteId, Integer state);

    /**
     * 批量将已发布且到开始时间的投票置为已开始（定时任务用）
     */
    int updateAllStartVote();

    /**
     * 批量将已开始且到结束时间的投票置为已结束（定时任务用）
     */
    int updateAllEndVote();
}