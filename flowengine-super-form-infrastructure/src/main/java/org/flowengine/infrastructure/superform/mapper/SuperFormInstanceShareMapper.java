package org.flowengine.infrastructure.superform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceShare;

/**
 * 超级表单实例分享关系 Mapper
 * <p>
 * 20261108-chenweihua：新增分享关系 Mapper，条件查询在 RepositoryImpl 中用
 * LambdaQueryWrapper 拼装，此处不写 XML。
 */
@Mapper
public interface SuperFormInstanceShareMapper extends BaseMapper<SuperFormInstanceShare> {
}
