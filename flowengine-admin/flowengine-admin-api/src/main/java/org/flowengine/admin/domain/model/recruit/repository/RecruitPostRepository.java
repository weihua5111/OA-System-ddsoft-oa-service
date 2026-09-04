package org.flowengine.admin.domain.model.recruit.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.application.recruit.dto.RecruitPostQueryDTO;
import org.flowengine.admin.domain.model.recruit.entity.RecruitPostEntity;

import java.util.List;
import java.util.Optional;

/**
 * 招聘信息仓储接口
 *
 * 开发时间：2026-09-04
 * 职责：定义招聘信息的数据访问接口
 */
public interface RecruitPostRepository {

    /**
     * 根据ID查询招聘信息
     *
     * @param id 招聘信息ID
     * @return 招聘信息实体
     */
    Optional<RecruitPostEntity> findById(Long id);

    /**
     * 分页查询招聘信息
     *
     * @param page 分页对象
     * @param query 查询条件
     * @return 分页结果
     */
    IPage<RecruitPostEntity> selectPage(Page<RecruitPostEntity> page, RecruitPostQueryDTO query);

    /**
     * 查询热门招聘信息列表
     *
     * @param limit 限制数量
     * @return 招聘信息列表
     */
    List<RecruitPostEntity> selectHotList(Integer limit);

    /**
     * 保存招聘信息
     *
     * @param entity 招聘信息实体
     * @return 保存后的ID
     */
    Long save(RecruitPostEntity entity);

    /**
     * 更新招聘信息
     *
     * @param entity 招聘信息实体
     * @return 是否更新成功
     */
    boolean updateById(RecruitPostEntity entity);

    /**
     * 根据ID删除招聘信息
     *
     * @param id 招聘信息ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 增加投递人数
     *
     * @param id 招聘信息ID
     * @return 是否更新成功
     */
    boolean incrementApplyNum(Long id);

    /**
     * 减少投递人数
     *
     * @param id 招聘信息ID
     * @return 是否更新成功
     */
    boolean decrementApplyNum(Long id);

    /**
     * 增加浏览次数
     *
     * @param id 招聘信息ID
     * @return 是否更新成功
     */
    boolean incrementViewCount(Long id);
}
