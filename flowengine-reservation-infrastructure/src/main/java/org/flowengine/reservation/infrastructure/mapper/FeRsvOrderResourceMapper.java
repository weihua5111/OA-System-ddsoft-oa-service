package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvOrderResourcePO;
import org.flowengine.reservation.domain.entity.FeRsvOrderResource;

/**
 * FeRsvOrderResource 数据访问。
 * 20261007-chenweihua：只继承 BaseMapper，不额外写方法——MyBatis-Plus 的条件构造器已覆盖
 * 本表全部查询形态（含乐观锁条件更新），新增方法只会把 SQL 从仓储实现挪进 Mapper，
 * 反而让「在哪里过滤 del_flag」变成两处可写。查询条件的组装统一放在 Repository 实现里。
 */
@Mapper
public interface FeRsvOrderResourceMapper extends BaseMapper<FeRsvOrderResourcePO> {
}
