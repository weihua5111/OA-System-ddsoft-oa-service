package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPartPO;

/**
 * 配件 / 耗材 Mapper。
 * 20261007-chenweihua：库存扣减与时段库存同一条纪律——只走条件更新，绝不先查后写。
 */
@Mapper
public interface FeRsvPartMapper extends BaseMapper<FeRsvPartPO> {

    /**
     * 条件扣减库存。
     *
     * <p>{@code stock >= count} 下界必须带：否则重复扣减（录入结果被提交两次）会把库存减成负数，
     * 而负库存在报表里看起来仍是个正常数字，只会在实际领料时才发现对不上。
     *
     * @param id    配件主键
     * @param count 扣减数量，必须 ≥ 1
     * @return 影响行数；0 表示库存不足或配件不存在
     */
    @Update("UPDATE fe_rsv_part SET stock = stock - #{count}, update_time = NOW() "
            + "WHERE id = #{id} AND del_flag = '0' AND status = '0' AND stock >= #{count}")
    int decreaseStock(@Param("id") Long id, @Param("count") int count);
}