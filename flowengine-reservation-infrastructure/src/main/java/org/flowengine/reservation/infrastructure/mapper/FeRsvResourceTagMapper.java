package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvResourceTagPO;

/**
 * 资源标签 Mapper。
 * 纯 CRUD，无非平凡 SQL。
 * 泛型由领域实体改为持久化对象 FeRsvResourceTagPO（规范 §5.3）。
 */
@Mapper
public interface FeRsvResourceTagMapper extends BaseMapper<FeRsvResourceTagPO> {
}