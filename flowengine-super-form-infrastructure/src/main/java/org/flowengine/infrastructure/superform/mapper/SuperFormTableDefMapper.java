package org.flowengine.infrastructure.superform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.superform.domain.model.entity.SuperFormTableDef;

/**
 * 超级表格定义 Mapper
 * <p>
 * 20261108-chenweihua：新增超级表格定义 Mapper。
 */
@Mapper
public interface SuperFormTableDefMapper extends BaseMapper<SuperFormTableDef> {
}
