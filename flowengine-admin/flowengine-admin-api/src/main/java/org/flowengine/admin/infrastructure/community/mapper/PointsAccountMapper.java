package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.community.entity.PointsAccountEntity;

/**
 * 积分账户 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface PointsAccountMapper extends BaseMapper<PointsAccountEntity> {

    /**
     * 根据用户ID查询账户
     */
    PointsAccountEntity selectByUserId(@Param("userId") Long userId);

    /**
     * 幂等创建积分账户。
     *
     * <p>同一用户可能因页面并行请求同时触发账户初始化，PostgreSQL 的冲突忽略语义
     * 可以确保唯一索引竞争时不会抛出重复键异常。创建后调用方应再次查询账户。</p>
     *
     * @return 1 表示本次创建，0 表示账户已由其他请求创建
     */
    int insertIfAbsent(@Param("id") Long id,
                       @Param("userId") Long userId,
                       @Param("userName") String userName,
                       @Param("tenantCode") String tenantCode);

    /**
     * 冻结积分（用于悬赏）：可用积分减少，冻结积分增加
     * 通过乐观锁保证并发安全
     *
     * @return 影响行数；0 表示余额不足或乐观锁冲突
     */
    int freezePoints(@Param("userId") Long userId,
                     @Param("delta") int delta,
                     @Param("version") int version);

    /**
     * 解冻并扣除积分：冻结积分减少，总积分减少
     * 用于退还悬赏（用户撤回问题）
     */
    int unfreezeAndDeduct(@Param("userId") Long userId,
                          @Param("delta") int delta,
                          @Param("version") int version);

    /**
     * 直接增加积分：总积分增加，可用积分增加
     * 用于给答主结算悬赏
     */
    int incrementPoints(@Param("userId") Long userId,
                        @Param("delta") int delta,
                        @Param("version") int version);

    /**
     * 答主结算：把冻结中的积分从提问者转移到答主
     * 这里分两步：先给答主 +delta，再给提问者 -delta & -frozen
     * 但同一个事务里走两条 SQL 更清晰，方法拆分如下
     */

    /**
     * 答主解冻到答主可用
     */
    int settleToAnswerer(@Param("userId") Long userId,
                         @Param("delta") int delta,
                         @Param("version") int version);
}