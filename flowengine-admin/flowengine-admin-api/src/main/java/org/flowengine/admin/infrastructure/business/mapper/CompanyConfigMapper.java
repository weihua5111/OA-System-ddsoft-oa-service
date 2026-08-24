package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.CompanyConfigEntity;

/**
 * 公司配置Mapper
 */
@Mapper
public interface CompanyConfigMapper extends BaseMapper<CompanyConfigEntity> {
}
