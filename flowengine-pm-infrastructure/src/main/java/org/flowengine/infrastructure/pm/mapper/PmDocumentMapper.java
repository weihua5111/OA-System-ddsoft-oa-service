package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmDocumentPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_document Mapper（ */
@Mapper
public interface PmDocumentMapper extends BaseMapper<PmDocumentPO> {
}
