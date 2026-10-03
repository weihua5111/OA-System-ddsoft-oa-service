package org.flowengine.infrastructure.avue.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.avue.domain.model.entity.FreeFlowInst;

/**
 * 自由流实例 Mapper（BaseMapper 单表能力 + RepositoryImpl 内 LambdaWrapper 条件查询）
 * 20261003-chenweihua：口径对齐同包 AvueConfigMapper；无手写 XML。
 */
@Mapper
public interface FreeFlowInstMapper extends BaseMapper<FreeFlowInst> {
}
