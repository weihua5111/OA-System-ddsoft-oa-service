package org.flowengine.admin.domain.model.community.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.domain.model.community.entity.AnswerEntity;

import java.util.List;
import java.util.Optional;

/**
 * 问答回答仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义问答回答的数据访问接口
 */
public interface AnswerRepository {

    /**
     * 根据ID查询回答
     * 
     * @param id 回答ID
     * @return 回答实体
     */
    Optional<AnswerEntity> findById(Long id);

    /**
     * 根据问题ID查询回答列表
     * 
     * @param questionId 问题ID
     * @return 回答列表
     */
    List<AnswerEntity> findByQuestionId(Long questionId);

    /**
     * 根据用户ID查询回答列表
     * 
     * @param userId 用户ID
     * @return 回答列表
     */
    List<AnswerEntity> findByUserId(Long userId);

    /**
     * 查询被采纳的回答
     * 
     * @param questionId 问题ID
     * @return 被采纳的回答
     */
    Optional<AnswerEntity> findAcceptedByQuestionId(Long questionId);

    /**
     * 统计问题回答数量
     * 
     * @param questionId 问题ID
     * @return 回答数量
     */
    Long countByQuestionId(Long questionId);

    /**
     * 保存回答
     * 
     * @param entity 回答实体
     * @return 保存后的ID
     */
    Long save(AnswerEntity entity);

    /**
     * 更新回答
     * 
     * @param entity 回答实体
     * @return 是否更新成功
     */
    boolean update(AnswerEntity entity);

    /**
     * 根据ID删除回答
     * 
     * @param id 回答ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 采纳回答
     * 
     * @param answerId 回答ID
     * @return 是否采纳成功
     */
    boolean acceptAnswer(Long answerId);

    /**
     * 取消采纳回答
     * 
     * @param questionId 问题ID
     * @return 是否取消成功
     */
    boolean cancelAccept(Long questionId);

    /**
     * 增加点赞数量
     * 
     * @param answerId 回答ID
     * @return 是否更新成功
     */
    boolean incrementLikeCount(Long answerId);

    /**
     * 减少点赞数量
     *
     * @param answerId 回答ID
     * @return 是否更新成功
     */
    boolean decrementLikeCount(Long answerId);

    /**
     * 分页查询回答列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param questionId 问题ID
     * @return 分页结果
     */
    IPage<AnswerVO> findAnswerPage(Integer pageNo, Integer pageSize, Long questionId);
}
