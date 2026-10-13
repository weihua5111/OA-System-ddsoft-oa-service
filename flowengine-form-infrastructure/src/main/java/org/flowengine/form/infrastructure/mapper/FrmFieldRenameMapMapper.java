package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.form.infrastructure.persistence.po.FrmFieldRenameMapPO;
import org.springframework.stereotype.Repository;

/**
 * 20261013-chenweihua: 字段关联映射 Mapper
 * @author chenweihua
 */
@Mapper
@Repository
public interface FrmFieldRenameMapMapper extends BaseMapper<FrmFieldRenameMapPO> {
}
