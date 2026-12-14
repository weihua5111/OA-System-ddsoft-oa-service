package org.flowengine.infrastructure.superform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstancePO;

/**
 * 超级表单实例 Mapper
 * <p>
 * 新增超级表单实例 Mapper，条件查询在 RepositoryImpl 中用
 * LambdaQueryWrapper 拼装，此处不写 XML。
 */
@Mapper
public interface SuperFormInstanceMapper extends BaseMapper<SuperFormInstancePO> {
}
