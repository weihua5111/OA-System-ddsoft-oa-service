package org.flowengine.admin.domain.model.recruit.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.application.recruit.dto.InterviewQueryDTO;
import org.flowengine.admin.domain.model.recruit.entity.InterviewEntity;

import java.util.List;
import java.util.Optional;

/**
 * 面试安排仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义面试安排的数据访问接口
 */
public interface InterviewRepository {

    /**
     * 根据ID查询面试安排
     *
     * @param id 面试安排ID
     * @return 面试安排实体
     */
    Optional<InterviewEntity> findById(Long id);

    /**
     * 分页查询面试安排
     *
     * @param page 分页对象
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<InterviewEntity> selectPage(Page<InterviewEntity> page, InterviewQueryDTO query);

    /**
     * 根据简历ID查询面试安排列表
     *
     * @param resumeId 简历ID
     * @return 面试安排列表
     */
    List<InterviewEntity> selectByResumeId(Long resumeId);

    /**
     * 根据面试官ID查询面试安排列表
     *
     * @param interviewerId 面试官ID
     * @return 面试安排列表
     */
    List<InterviewEntity> selectByInterviewerId(Long interviewerId);

    /**
     * 查询待处理面试安排列表
     *
     * @return 面试安排列表
     */
    List<InterviewEntity> selectPendingList();

    /**
     * 保存面试安排
     *
     * @param entity 面试安排实体
     * @return 保存后的ID
     */
    Long save(InterviewEntity entity);

    /**
     * 更新面试安排
     *
     * @param entity 面试安排实体
     * @return 是否更新成功
     */
    boolean updateById(InterviewEntity entity);

    /**
     * 根据ID删除面试安排
     *
     * @param id 面试安排ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 更新面试状态和结果
     *
     * @param id 面试安排ID
     * @param status 状态
     * @param result 结果
     * @return 是否更新成功
     */
    boolean updateStatus(Long id, String status, String result);
}
