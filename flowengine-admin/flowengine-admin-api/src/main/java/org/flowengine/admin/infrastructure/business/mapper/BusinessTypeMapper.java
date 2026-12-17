package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.BusinessTypeEntity;

/**
 * 业务类型Mapper
 *
 * <p>20261214-恢复：原 market 模块的 BusinessTypeMapper 随 8cf7a1ca0 被删，此处按本模块约定重建。</p>
 */
@Mapper
public interface BusinessTypeMapper extends BaseMapper<BusinessTypeEntity> {
}
