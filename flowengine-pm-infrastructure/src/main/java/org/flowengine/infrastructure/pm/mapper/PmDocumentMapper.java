package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.pm.domain.model.entity.PmDocument;
import org.apache.ibatis.annotations.Mapper;

/** pm_document Mapper（ */
@Mapper
public interface PmDocumentMapper extends BaseMapper<PmDocument> {
}
