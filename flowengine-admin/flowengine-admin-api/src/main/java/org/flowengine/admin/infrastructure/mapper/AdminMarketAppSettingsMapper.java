package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.entity.AdminMarketAppSettings;

@Mapper
public interface AdminMarketAppSettingsMapper extends BaseMapper<AdminMarketAppSettings> {
}
