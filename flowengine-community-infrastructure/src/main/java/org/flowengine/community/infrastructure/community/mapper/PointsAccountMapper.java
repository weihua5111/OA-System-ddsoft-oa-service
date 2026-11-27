package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.PointsAccountPO;

@Mapper
public interface PointsAccountMapper extends BaseMapper<PointsAccountPO> {

    /** 冻结积分：frozen + amount, available - amount；要求 available >= amount（条件保证） */
    int freezePoints(@Param("userId") Long userId, @Param("amount") int amount);

    /** 解冻退还：frozen - amount, available + amount；要求 frozen >= amount，返回 0 即余额不足 */
    int settleFrozen(@Param("userId") Long userId, @Param("amount") int amount);

    /** 消费冻结：frozen - amount, total - amount（采纳结算时提问者侧支出，积分转移给答主） */
    int debitFromFrozen(@Param("userId") Long userId, @Param("amount") int amount);

    /** 直接加可用积分（答主奖励） */
    int creditToTotal(@Param("userId") Long userId, @Param("amount") int amount);

    /** 管理员手工调整（正加负减） */
    int adminAdjust(@Param("userId") Long userId, @Param("delta") int delta);

    /** 扣减可用与总积分（问答悬赏转移扣回）：允许扣成负数，无余额充足守卫 20261126-chenweihua */
    int debitAvailable(@Param("userId") Long userId, @Param("amount") int amount);
}
