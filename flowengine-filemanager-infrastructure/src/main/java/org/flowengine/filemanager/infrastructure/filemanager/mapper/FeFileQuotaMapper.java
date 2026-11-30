package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileQuotaPO;

/**
 * 03 文件存储配额 Mapper。
 */
@Mapper
public interface FeFileQuotaMapper extends BaseMapper<FeFileQuotaPO> {
}