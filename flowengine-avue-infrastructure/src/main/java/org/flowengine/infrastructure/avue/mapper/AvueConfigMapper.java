package org.flowengine.infrastructure.avue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.avue.persistence.AvueConfigPO;

/**
 * Avue 配置 Mapper（MyBatis-Plus BaseMapper）
 * <p>
 * 继承 BaseMapper 即可获得单表 CRUD 能力，无需手写 XML。M4 后 mapper 参数为 infra 侧 PO，实体↔PO 由转换器承接。
 * 复杂查询可通过 LambdaQueryWrapper 在 RepositoryImpl 中构建。
 *
 */
@Mapper
public interface AvueConfigMapper extends BaseMapper<AvueConfigPO> {
}
