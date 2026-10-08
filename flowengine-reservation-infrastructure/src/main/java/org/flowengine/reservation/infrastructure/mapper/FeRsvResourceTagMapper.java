package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.domain.entity.FeRsvResourceTag;

/**
 * 资源标签 Mapper。
 * 20261007-chenweihua：纯 CRUD，无非平凡 SQL。
 */
@Mapper
public interface FeRsvResourceTagMapper extends BaseMapper<FeRsvResourceTag> {
}