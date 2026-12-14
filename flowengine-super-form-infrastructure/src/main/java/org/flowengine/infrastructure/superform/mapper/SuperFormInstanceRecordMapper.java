package org.flowengine.infrastructure.superform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.superform.persistence.SuperFormInstanceRecordPO;

/**
 * 超级表单实例记录关联 Mapper
 * <p>
 * 新增超级表单实例记录关联 Mapper。
 */
@Mapper
public interface SuperFormInstanceRecordMapper extends BaseMapper<SuperFormInstanceRecordPO> {
}
