package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.form.infrastructure.persistence.po.FrmDdlLogPO;
import org.springframework.stereotype.Repository;

/**
 * 20260723-DDL 审计 Mapper
 * @author 陈伟华
 */
@Mapper
@Repository
public interface FrmDdlLogMapper extends BaseMapper<FrmDdlLogPO> {
}