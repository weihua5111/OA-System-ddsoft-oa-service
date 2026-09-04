package org.flowengine.admin.domain.model.community.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.vo.MicroblogCommentVO;
import org.flowengine.admin.domain.model.community.entity.MicroblogCommentEntity;

import java.util.List;
import java.util.Optional;

/**
 * 微博评论仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义微博评论的数据访问接口
 */
public interface MicroblogCommentRepository {

    /**
     * 根据ID查询评论
     * 
     * @param id 评论ID
     * @return 评论实体
     */
    Optional<MicroblogCommentEntity> findById(Long id);

    /**
     * 根据微博ID查询评论列表
     * 
     * @param microblogId 微博ID
     * @return 评论列表
     */
    List<MicroblogCommentEntity> findByMicroblogId(Long microblogId);

    /**
     * 根据微博ID查询评论列表（顶级评论）
     * 
     * @param microblogId 微博ID
     * @return 评论列表
     */
    List<MicroblogCommentEntity> findTopLevelByMicroblogId(Long microblogId);

    /**
     * 根据回复ID查询子评论列表
     * 
     * @param replyId 回复ID
     * @return 子评论列表
     */
    List<MicroblogCommentEntity> findByReplyId(Long replyId);

    /**
     * 根据用户ID查询评论列表
     * 
     * @param userId 用户ID
     * @return 评论列表
     */
    List<MicroblogCommentEntity> findByUserId(Long userId);

    /**
     * 统计微博评论数量
     * 
     * @param microblogId 微博ID
     * @return 评论数量
     */
    Long countByMicroblogId(Long microblogId);

    /**
     * 保存评论
     * 
     * @param entity 评论实体
     * @return 保存后的ID
     */
    Long save(MicroblogCommentEntity entity);

    /**
     * 更新评论
     * 
     * @param entity 评论实体
     * @return 是否更新成功
     */
    boolean update(MicroblogCommentEntity entity);

    /**
     * 根据ID删除评论
     * 
     * @param id 评论ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 根据微博ID删除所有评论
     *
     * @param microblogId 微博ID
     * @return 是否删除成功
     */
    boolean deleteByMicroblogId(Long microblogId);

    /**
     * 分页查询微博评论列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param microblogId 微博ID
     * @return 分页结果
     */
    IPage<MicroblogCommentVO> findCommentPage(Integer pageNo, Integer pageSize, Long microblogId);
}
