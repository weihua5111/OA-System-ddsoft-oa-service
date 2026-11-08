package org.flowengine.infrastructure.superform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceLog;

/**
 * 超级表单实例操作日志 Mapper
 * <p>
 * 20261108-chenweihua：新增操作日志 Mapper，条件查询在 RepositoryImpl 中用
 * LambdaQueryWrapper 拼装，此处不写 XML。
 */
@Mapper
public interface SuperFormInstanceLogMapper extends BaseMapper<SuperFormInstanceLog> {
}
