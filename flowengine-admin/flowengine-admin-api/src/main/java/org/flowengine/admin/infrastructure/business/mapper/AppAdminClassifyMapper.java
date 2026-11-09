package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.AppAdminClassifyEntity;

/**
 * /app-admin 独立应用分类 Mapper。
 *
 * <p>列表、树、详情全部用 LambdaQueryWrapper 表达，无需自定义 SQL 与 XML；
 * 逻辑删除由实体上的 @TableLogic 统一附加 del_flag = '0'。
 */
@Mapper
public interface AppAdminClassifyMapper extends BaseMapper<AppAdminClassifyEntity> {
}
