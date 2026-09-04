package org.flowengine.admin.domain.model.community.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.dto.QuestionnaireQueryDTO;
import org.flowengine.admin.application.community.vo.QuestionnaireVO;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireEntity;

import java.util.Optional;

/**
 * 问卷仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义问卷的持久化操作接口
 */
public interface QuestionnaireRepository {

    /**
     * 根据ID查询问卷
     * 
     * @param id 问卷ID
     * @return 问卷实体
     */
    Optional<QuestionnaireEntity> findById(Long id);

    /**
     * 保存问卷
     * 
     * @param entity 问卷实体
     * @return 保存后的问卷实体
     */
    QuestionnaireEntity save(QuestionnaireEntity entity);

    /**
     * 更新问卷
     * 
     * @param entity 问卷实体
     * @return 是否更新成功
     */
    boolean updateById(QuestionnaireEntity entity);

    /**
     * 根据ID删除问卷
     *
     * @param id 问卷ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 分页查询问卷列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<QuestionnaireVO> findQuestionnairePage(Integer pageNo, Integer pageSize, QuestionnaireQueryDTO dto);

    /**
     * 分页查询我的问卷列表
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param userId 用户ID
     * @param dto 查询条件
     * @return 分页结果
     */
    IPage<QuestionnaireVO> findMyQuestionnairePage(Integer pageNo, Integer pageSize, Long userId, QuestionnaireQueryDTO dto);
}
