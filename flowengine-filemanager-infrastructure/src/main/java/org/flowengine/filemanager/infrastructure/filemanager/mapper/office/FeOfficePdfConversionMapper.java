package org.flowengine.filemanager.infrastructure.filemanager.mapper.office;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.office.FeOfficePdfConversionPO;

/**
 * 20260405-PDF转换记录Mapper
 */
@Mapper
public interface FeOfficePdfConversionMapper extends BaseMapper<FeOfficePdfConversionPO> {
}