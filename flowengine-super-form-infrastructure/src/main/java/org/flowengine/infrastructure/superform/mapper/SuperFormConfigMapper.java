package org.flowengine.infrastructure.superform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;

/**
 * 超级表单配置 Mapper（MyBatis-Plus BaseMapper）
 * <p>
 * 继承 BaseMapper 即可获得单表 CRUD 能力，无需手写 XML。
 * 复杂查询通过 LambdaQueryWrapper 在 RepositoryImpl 中构建。
 *
 * 20261107-chenweihua：新增超级表单配置 Mapper。
 */
@Mapper
public interface SuperFormConfigMapper extends BaseMapper<SuperFormConfig> {
}
