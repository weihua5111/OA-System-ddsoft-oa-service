package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvResourcePO;

/**
 * 受约资源 Mapper。
 * 20261007-chenweihua：继承 MyBatis-Plus BaseMapper，CRUD 直接复用；
 * 仅 listByServiceId / page 等带业务过滤的查询走仓储封装（显式 del_flag）。
 */
@Mapper
public interface FeRsvResourceMapper extends BaseMapper<FeRsvResourcePO> {
}
