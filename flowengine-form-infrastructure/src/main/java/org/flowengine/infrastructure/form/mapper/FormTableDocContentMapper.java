package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.form.persistence.FormTableDocContentPO;

/**
 * 表单数据表文档内容 Mapper（由 @MapperScan("org.flowengine.**.mapper") 注册）。
 */
@Mapper
public interface FormTableDocContentMapper extends BaseMapper<FormTableDocContentPO> {
}
