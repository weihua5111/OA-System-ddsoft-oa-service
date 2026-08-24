package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.DeptScopeSetting;

/**
 * 部门配置 Mapper
 *
 * @author 陈伟华
 */
@Mapper
public interface DeptScopeSettingMapper extends BaseMapper<DeptScopeSetting> {
}