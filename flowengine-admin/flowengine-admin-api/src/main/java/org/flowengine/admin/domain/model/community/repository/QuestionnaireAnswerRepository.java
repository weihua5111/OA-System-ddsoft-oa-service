package org.flowengine.admin.domain.model.community.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireAnswerEntity;

import java.util.List;
import java.util.Optional;

/**
 * 问卷回答仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义问卷回答的数据访问接口
 */
public interface QuestionnaireAnswerRepository {

    /**
     * 根据ID查询问卷回答
     * 
     * @param id 回答ID
     * @return 问卷回答实体
     */
    Optional<QuestionnaireAnswerEntity> findById(Long id);

    /**
     * 根据问卷ID查询回答列表
     * 
     * @param questionnaireId 问卷ID
     * @return 回答列表
     */
    List<QuestionnaireAnswerEntity> findByQuestionnaireId(Long questionnaireId);

    /**
     * 根据用户ID查询回答列表
     * 
     * @param userId 用户ID
     * @return 回答列表
     */
    List<QuestionnaireAnswerEntity> findByUserId(Long userId);

    /**
     * 根据问卷ID和用户ID查询回答
     * 
     * @param questionnaireId 问卷ID
     * @param userId 用户ID
     * @return 问卷回答实体
     */
    Optional<QuestionnaireAnswerEntity> findByQuestionnaireIdAndUserId(Long questionnaireId, Long userId);

    /**
     * 统计问卷回答数量
     * 
     * @param questionnaireId 问卷ID
     * @return 回答数量
     */
    Long countByQuestionnaireId(Long questionnaireId);

    /**
     * 检查用户是否已回答问卷
     * 
     * @param questionnaireId 问卷ID
     * @param userId 用户ID
     * @return 是否已回答
     */
    boolean existsByQuestionnaireIdAndUserId(Long questionnaireId, Long userId);

    /**
     * 保存问卷回答
     * 
     * @param entity 问卷回答实体
     * @return 保存后的ID
     */
    Long save(QuestionnaireAnswerEntity entity);

    /**
     * 更新问卷回答
     * 
     * @param entity 问卷回答实体
     * @return 是否更新成功
     */
    boolean update(QuestionnaireAnswerEntity entity);

    /**
     * 根据ID删除问卷回答
     * 
     * @param id 回答ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 根据问卷ID删除所有回答
     * 
     * @param questionnaireId 问卷ID
     * @return 是否删除成功
     */
    boolean deleteByQuestionnaireId(Long questionnaireId);

    /**
     * 分页查询问卷回答列表
     * 
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param questionnaireId 问卷ID
     * @return 分页结果
     */
    IPage<AnswerVO> findAnswerPage(Integer pageNo, Integer pageSize, Long questionnaireId);

    /**
     * 分页查询用户的回答记录
     * 
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param userId 用户ID
     * @return 分页结果
     */
    IPage<AnswerVO> findMyAnswerPage(Integer pageNo, Integer pageSize, Long userId);
}
