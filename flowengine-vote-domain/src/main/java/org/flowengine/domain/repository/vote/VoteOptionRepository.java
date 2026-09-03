package org.flowengine.domain.repository.vote;

import org.flowengine.domain.model.vote.aggregate.VoteOption;

import java.util.List;

/**
 * 投票选项仓储接口（DDD 端口）
 *
 * @author 陈伟华
 * @date 2026-09-04
 */
public interface VoteOptionRepository {

    /**
     * 新增投票选项
     *
     * @return 写入后回填的主键
     */
    Long insert(VoteOption option);

    /**
     * 按主键更新投票选项
     *
     * @return 是否成功
     */
    boolean updateById(VoteOption option);

    /**
     * 根据投票ID删除其全部选项
     *
     * @return 受影响行数
     */
    int deleteByParentId(Long parentId);

    /**
     * 根据投票ID查询其全部选项
     */
    List<VoteOption> selectByParentId(Long parentId);
}