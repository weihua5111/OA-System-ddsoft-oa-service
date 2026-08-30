package org.flowengine.infrastructure.avue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.avue.domain.model.entity.AvueConfig;

/**
 * Avue 配置 Mapper（MyBatis-Plus BaseMapper）
 * <p>
 * 继承 BaseMapper 即可获得单表 CRUD 能力，无需手写 XML。
 * 复杂查询可通过 LambdaQueryWrapper 在 RepositoryImpl 中构建。
 *
 * @author FlowEngine Team
 */
@Mapper
public interface AvueConfigMapper extends BaseMapper<AvueConfig> {
}
