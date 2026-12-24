package org.flowengine.infrastructure.form.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.form.persistence.FormTableDocPO;

/**
 * 表单数据表文档 Mapper（由 @MapperScan("org.flowengine.**.mapper") 注册）。
 */
@Mapper
public interface FormTableDocMapper extends BaseMapper<FormTableDocPO> {
}
