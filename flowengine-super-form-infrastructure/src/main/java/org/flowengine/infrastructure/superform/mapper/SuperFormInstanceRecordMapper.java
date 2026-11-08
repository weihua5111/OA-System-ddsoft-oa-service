package org.flowengine.infrastructure.superform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceRecord;

/**
 * 超级表单实例记录关联 Mapper
 * <p>
 * 20261108-chenweihua：新增超级表单实例记录关联 Mapper。
 */
@Mapper
public interface SuperFormInstanceRecordMapper extends BaseMapper<SuperFormInstanceRecord> {
}
