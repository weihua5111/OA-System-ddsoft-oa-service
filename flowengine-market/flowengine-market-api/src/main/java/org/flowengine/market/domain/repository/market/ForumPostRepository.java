package org.flowengine.market.domain.repository.market;

import org.flowengine.market.domain.model.aggregate.ForumPost;

import java.util.List;
import java.util.Optional;

/**
 * 论坛帖子仓储接口
 * <p>
 * 定义论坛帖子聚合根的持久化操作接口，位于领域层。
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface ForumPostRepository {

    /**
     * 根据ID查询帖子
     *
     * @param id 帖子ID
     * @return 论坛帖子聚合根
     */
    Optional<ForumPost> findById(String id);

    /**
     * 根据用户ID查询帖子列表
     *
     * @param userId 用户ID
     * @return 帖子列表
     */
    List<ForumPost> findByUserId(String userId);

    /**
     * 根据分类查询帖子列表
     *
     * @param category 分类
     * @return 帖子列表
     */
    List<ForumPost> findByCategory(String category);

    /**
     * 查询所有帖子
     *
     * @return 帖子列表
     */
    List<ForumPost> findAll();

    /**
     * 保存帖子
     *
     * @param post 论坛帖子聚合根
     * @return 保存后的帖子
     */
    ForumPost save(ForumPost post);

    /**
     * 删除帖子
     *
     * @param id 帖子ID
     */
    void deleteById(String id);

    /**
     * 递增浏览数
     *
     * @param id 帖子ID
     * @return 更新行数
     */
    int incrementViewCount(String id);

    /**
     * 递增点赞数
     *
     * @param id 帖子ID
     * @return 更新行数
     */
    int incrementLikeCount(String id);

    /**
     * 递减点赞数
     *
     * @param id 帖子ID
     * @return 更新行数
     */
    int decrementLikeCount(String id);

    /**
     * 递增回复数
     *
     * @param id 帖子ID
     * @return 更新行数
     */
    int incrementReplyCount(String id);

    /**
     * 设置/取消精华
     *
     * @param id 帖子ID
     * @param isEssence 是否精华
     * @return 更新行数
     */
    int setEssence(String id, String isEssence);
}
