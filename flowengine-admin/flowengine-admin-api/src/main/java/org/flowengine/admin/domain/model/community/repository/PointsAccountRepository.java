package org.flowengine.admin.domain.model.community.repository;

import org.flowengine.admin.domain.model.community.entity.PointsAccountEntity;

import java.util.Optional;

/**
 * 积分账户仓储接口
 * 
 * 开发时间：2026-09-04
 * 职责：定义积分账户的持久化操作接口
 */
public interface PointsAccountRepository {

    /**
     * 根据用户ID查询积分账户
     * 
     * @param userId 用户ID
     * @return 积分账户实体
     */
    Optional<PointsAccountEntity> findByUserId(Long userId);

    /**
     * 保存积分账户
     * 
     * @param entity 积分账户实体
     * @return 保存后的积分账户实体
     */
    PointsAccountEntity save(PointsAccountEntity entity);

    /**
     * 更新积分账户
     * 
     * @param entity 积分账户实体
     * @return 是否更新成功
     */
    boolean updateById(PointsAccountEntity entity);

    /**
     * 冻结积分
     * 
     * @param userId 用户ID
     * @param points 积分数量
     * @param version 版本号
     * @return 影响行数
     */
    int freezePoints(Long userId, Integer points, Integer version);

    /**
     * 结算给回答者
     * 
     * @param answererId 回答者ID
     * @param points 积分数量
     * @param version 版本号
     * @return 影响行数
     */
    int settleToAnswerer(Long answererId, Integer points, Integer version);

    /**
     * 解冻并扣减
     * 
     * @param askerId 提问者ID
     * @param points 积分数量
     * @param version 版本号
     * @return 影响行数
     */
    int unfreezeAndDeduct(Long askerId, Integer points, Integer version);

    /**
     * 插入账户（如果不存在）
     * 
     * @param id 账户ID
     * @param userId 用户ID
     * @param userName 用户名
     * @param tenantCode 租户编码
     */
    void insertIfAbsent(Long id, Long userId, String userName, String tenantCode);
}
