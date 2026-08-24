package org.flowengine.admin.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.entity.AdminPanelManagement;

@Mapper
public interface AdminPanelManagementMapper extends BaseMapper<AdminPanelManagement> {
}
