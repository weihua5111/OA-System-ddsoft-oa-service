package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileTagPO;

/**
 * 08 文件标签字典 Mapper。
 */
@Mapper
public interface FeFileTagMapper extends BaseMapper<FeFileTagPO> {
}