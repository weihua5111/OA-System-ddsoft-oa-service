package org.flowengine.admin.domain.model.community.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.dto.QuestionQueryDTO;
import org.flowengine.admin.application.community.vo.QuestionVO;
import org.flowengine.admin.domain.model.community.entity.QuestionEntity;

import java.util.Optional;

/**
 * 问题仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义问题的持久化操作接口
 */
public interface QuestionRepository {

    /**
     * 根据ID查询问题
     * 
     * @param id 问题ID
     * @return 问题实体
     */
    Optional<QuestionEntity> findById(Long id);

    /**
     * 保存问题
     * 
     * @param entity 问题实体
     * @return 保存后的问题实体
     */
    QuestionEntity save(QuestionEntity entity);

    /**
     * 更新问题
     * 
     * @param entity 问题实体
     * @return 是否更新成功
     */
    boolean updateById(QuestionEntity entity);

    /**
     * 根据ID删除问题
     *
     * @param id 问题ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 分页查询问题列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<QuestionVO> findQuestionPage(Integer pageNo, Integer pageSize, QuestionQueryDTO dto);

    /**
     * 分页查询我的问题列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param userId 用户ID
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<QuestionVO> findMyQuestionPage(Integer pageNo, Integer pageSize, Long userId, QuestionQueryDTO dto);
}
