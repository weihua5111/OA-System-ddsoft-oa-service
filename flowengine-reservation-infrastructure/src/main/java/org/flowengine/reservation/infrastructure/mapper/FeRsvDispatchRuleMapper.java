package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvDispatchRulePO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 派单规则 Mapper。
 * 20261007-chenweihua：jsonb 列（matchTags/ruleChain）由实体上的
 * {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理，无需手写 XML。
 */
public interface FeRsvDispatchRuleMapper extends BaseMapper<FeRsvDispatchRulePO> {

    /**
     * 条件推进轮流派单游标。
     *
     * 20261007-chenweihua：游标推进必须走单条条件更新。
     * 先查后写在并发派单下会让两个实例读到同一个游标值，
     * 都写回同一个 next，把本该轮给不同人的单派给同一个人——
     * 而负载均衡正是轮流派单要解决的问题，这种失效还不会报错，属静默错误。
     *
     * @param id     规则主键
     * @param expect 期望的当前游标值
     * @param next   新的游标值
     * @return 影响行数，0 表示已被他人推进
     */
    @Update("UPDATE fe_rsv_dispatch_rule SET cursor_value = #{next}, update_time = NOW() "
            + "WHERE id = #{id} AND del_flag = '0' AND cursor_value = #{expect}")
    int advanceCursor(@Param("id") Long id, @Param("expect") Long expect, @Param("next") Long next);
}
