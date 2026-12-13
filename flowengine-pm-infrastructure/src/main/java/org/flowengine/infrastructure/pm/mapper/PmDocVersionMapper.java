package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.infrastructure.pm.persistence.PmDocVersionPO;
import org.apache.ibatis.annotations.Mapper;

/** pm_doc_version Mapper（ */
@Mapper
public interface PmDocVersionMapper extends BaseMapper<PmDocVersionPO> {
}
