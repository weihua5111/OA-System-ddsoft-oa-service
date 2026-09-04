package org.flowengine.admin.domain.model.community.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.domain.model.community.entity.PointsRecordEntity;

import java.util.List;
import java.util.Optional;

/**
 * 积分流水仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义积分流水的数据访问接口
 */
public interface PointsRecordRepository {

    /**
     * 根据ID查询积分流水
     * 
     * @param id 流水ID
     * @return 积分流水实体
     */
    Optional<PointsRecordEntity> findById(Long id);

    /**
     * 根据用户ID查询积分流水列表
     * 
     * @param userId 用户ID
     * @return 积分流水列表
     */
    List<PointsRecordEntity> findByUserId(Long userId);

    /**
     * 根据用户ID和业务类型查询积分流水列表
     * 
     * @param userId 用户ID
     * @param bizType 业务类型
     * @return 积分流水列表
     */
    List<PointsRecordEntity> findByUserIdAndBizType(Long userId, String bizType);

    /**
     * 根据用户ID和关联业务ID查询积分流水
     * 
     * @param userId 用户ID
     * @param refId 关联业务ID
     * @return 积分流水实体
     */
    Optional<PointsRecordEntity> findByUserIdAndRefId(Long userId, Long refId);

    /**
     * 统计用户积分流水数量
     * 
     * @param userId 用户ID
     * @return 流水数量
     */
    Long countByUserId(Long userId);

    /**
     * 保存积分流水
     * 
     * @param entity 积分流水实体
     * @return 保存后的ID
     */
    Long save(PointsRecordEntity entity);

    /**
     * 更新积分流水
     * 
     * @param entity 积分流水实体
     * @return 是否更新成功
     */
    boolean update(PointsRecordEntity entity);

    /**
     * 根据ID删除积分流水
     * 
     * @param id 流水ID
     * @return 是否删除成功
     */
    boolean deleteById(Long id);

    /**
     * 批量保存积分流水
     *
     * @param entities 积分流水实体列表
     * @return 是否保存成功
     */
    boolean saveBatch(List<PointsRecordEntity> entities);

    /**
     * 分页查询用户积分流水
     *
     * @param pageNo 页码
     * @param pageSize 每页大小
     * @param userId 用户ID
     * @return 分页结果
     */
    IPage<PointsRecordEntity> findPageByUserId(Integer pageNo, Integer pageSize, Long userId);
}
