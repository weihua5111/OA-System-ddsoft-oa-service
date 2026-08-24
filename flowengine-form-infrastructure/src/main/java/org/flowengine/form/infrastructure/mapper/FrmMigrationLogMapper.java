package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.form.infrastructure.persistence.po.FrmMigrationLogPO;
import org.springframework.stereotype.Repository;

/**
 * 20260723-迁移日志 Mapper
 * @author 陈伟华
 */
@Mapper
@Repository
public interface FrmMigrationLogMapper extends BaseMapper<FrmMigrationLogPO> {
}