package org.flowengine.admin.domain.model.recruit.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.application.recruit.dto.ResumeQueryDTO;
import org.flowengine.admin.domain.model.recruit.entity.ResumeEntity;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 简历仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义简历的数据访问接口
 */
public interface ResumeRepository {

    /**
     * 根据ID查询简历
     *
     * @param id 简历ID
     * @return 简历实体
     */
    Optional<ResumeEntity> findById(Long id);

    /**
     * 分页查询简历
     *
     * @param page 分页对象
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<ResumeEntity> selectPage(Page<ResumeEntity> page, ResumeQueryDTO query);

    /**
     * 分页查询我的简历
     *
     * @param page 分页对象
     * @param userId 用户ID
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<ResumeEntity> selectMyPage(Page<ResumeEntity> page, Long userId, ResumeQueryDTO query);

    /**
     * 根据岗位ID查询简历列表
     *
     * @param postId 岗位ID
     * @return 简历列表
     */
    List<ResumeEntity> selectByPostId(Long postId);

    /**
     * 根据用户ID查询简历列表
     *
     * @param userId 用户ID
     * @return 简历列表
     */
    List<ResumeEntity> selectByUserId(Long userId);

    /**
     * 保存简历
     *
     * @param entity 简历实体
     * @return 保存后的ID
     */
    Long save(ResumeEntity entity);

    /**
     * 更新简历
     *
     * @param entity 简历实体
     * @return 是否更新成功
     */
    boolean updateById(ResumeEntity entity);

    /**
     * 根据ID删除简历
     *
     * @param id 简历ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 统计简历数量
     *
     * @return 统计结果
     */
    Map<String, Object> countStatistics();

    /**
     * 根据状态统计简历数量
     *
     * @param status 状态
     * @return 数量
     */
    Integer countByStatus(String status);

    /**
     * 统计今日投递数量
     *
     * @return 数量
     */
    Integer countTodayApply();
}
