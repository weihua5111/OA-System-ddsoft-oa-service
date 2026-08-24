package org.flowengine.infrastructure.persistence.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.persistence.po.DomainEventSnapshotPO;

/**
 * 20260409-ChenWeihua-新增：领域事件快照 Mapper
 *
 * @author ChenWeihua
 */
@Mapper
public interface DomainEventSnapshotMapper extends BaseMapper<DomainEventSnapshotPO> {
}
