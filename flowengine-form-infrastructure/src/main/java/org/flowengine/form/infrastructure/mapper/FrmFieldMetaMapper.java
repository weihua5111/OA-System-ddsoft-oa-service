package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldMetaPO;
import org.springframework.stereotype.Repository;

/**
 * Mapper
 */
@Mapper
@Repository
public interface FrmFieldMetaMapper extends BaseMapper<FrmFieldMetaPO> {
}