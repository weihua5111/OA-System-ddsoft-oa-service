package org.flowengine.infrastructure.studio.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.studio.domain.model.entity.StudioProject;

/**
 * Studio 项目 Mapper
 * <p>
 * 继承 BaseMapper 即获得单表 CRUD，无需手写 XML；复杂条件在 RepositoryImpl 用 LambdaQueryWrapper 构建。
 *
 * @author chenweihua
 */
@Mapper
public interface StudioProjectMapper extends BaseMapper<StudioProject> {
}
