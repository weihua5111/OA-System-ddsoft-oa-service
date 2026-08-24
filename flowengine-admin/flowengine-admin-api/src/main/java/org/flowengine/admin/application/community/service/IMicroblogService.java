package org.flowengine.admin.application.community.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.vo.MicroblogCommentVO;
import org.flowengine.admin.application.community.vo.MicroblogVO;

/**
 * 微博管理服务接口
 *
 * @author 陈伟华
 */
public interface IMicroblogService {

    /**
     * 分页查询微博列表
     */
    IPage<MicroblogVO> listPage(MicroblogQueryDTO dto, Long userId);

    /**
     * 获取微博详情
     */
    MicroblogVO getDetail(Long id, Long userId);

    /**
     * 发布微博
     */
    Long publish(MicroblogCreateDTO dto);

    /**
     * 更新微博
     */
    boolean update(Long id, MicroblogUpdateDTO dto);

    /**
     * 删除微博
     */
    boolean delete(Long id);

    /**
     * 评论微博
     */
    Long comment(Long microblogId, CommentCreateDTO dto);

    /**
     * 获取评论列表
     */
    IPage<MicroblogCommentVO> getCommentList(Long microblogId, int pageNo, int pageSize);

    /**
     * 点赞微博
     */
    boolean like(Long microblogId);

    /**
     * 取消点赞微博
     */
    boolean unlike(Long microblogId);

    /**
     * 转发微博
     */
    Long forward(Long microblogId, ForwardCreateDTO dto);

    /**
     * 获取我的微博
     */
    IPage<MicroblogVO> getMyMicroblogs(MicroblogQueryDTO dto);

    /**
     * 获取关注用户的微博
     */
    IPage<MicroblogVO> getFollowMicroblogs(MicroblogQueryDTO dto);
}
