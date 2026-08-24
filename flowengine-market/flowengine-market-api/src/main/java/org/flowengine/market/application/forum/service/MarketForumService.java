package org.flowengine.market.application.forum.service;

import org.flowengine.common.result.PageResult;
import org.flowengine.market.application.common.dto.ForumPostCreateDTO;
import org.flowengine.market.application.common.dto.ReplyDTO;
import org.flowengine.market.application.common.vo.ForumPostVO;

/**
 * 论坛服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface MarketForumService {

    /**
     * 分页查询帖子
     *
     * @param category 分类
     * @param pageNum  页码
     * @param pageSize 每页大小
     * @return 分页结果
     */
    PageResult<ForumPostVO> getPostPage(String category, int pageNum, int pageSize);

    /**
     * 获取帖子详情
     *
     * @param id 帖子ID
     * @return 帖子详情
     */
    ForumPostVO getPostDetail(String id);

    /**
     * 创建帖子
     *
     * @param dto    创建DTO
     * @param userId 用户ID
     * @return 帖子ID
     */
    String createPost(ForumPostCreateDTO dto, String userId);

    /**
     * 回复帖子
     *
     * @param postId 帖子ID
     * @param dto    回复DTO
     * @param userId 用户ID
     */
    void replyPost(String postId, ReplyDTO dto, String userId);
}
