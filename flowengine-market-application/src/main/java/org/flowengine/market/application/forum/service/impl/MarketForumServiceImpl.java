package org.flowengine.market.application.forum.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.market.application.common.dto.ForumPostCreateDTO;
import org.flowengine.market.application.common.dto.ReplyDTO;
import org.flowengine.market.application.common.vo.ForumPostVO;
import org.flowengine.market.application.forum.service.MarketForumService;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

/**
 * 论坛服务实现类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@Primary
@RequiredArgsConstructor
public class MarketForumServiceImpl implements MarketForumService {

    @Override
    public PageResult<ForumPostVO> getPostPage(String category, int pageNum, int pageSize) {
        log.info("查询论坛帖子列表, category={}, pageNum={}, pageSize={}", category, pageNum, pageSize);
        return PageResult.empty(pageNum, pageSize);
    }

    @Override
    public ForumPostVO getPostDetail(String id) {
        log.info("获取论坛帖子详情, id={}", id);
        return null;
    }

    @Override
    public String createPost(ForumPostCreateDTO dto, String userId) {
        log.info("创建论坛帖子, title={}, userId={}", dto.getTitle(), userId);
        return null;
    }

    @Override
    public void replyPost(String postId, ReplyDTO dto, String userId) {
        log.info("回复论坛帖子, postId={}, userId={}", postId, userId);
    }
}
