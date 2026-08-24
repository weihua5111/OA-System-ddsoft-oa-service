package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.ColumnEntity;

/**
 * 服务栏目 Mapper
 *
 * <p>2026-08-08 新增：用于支撑 /system/column/* 接口，详见 ColumnEntity 注释。</p>
 *
 * @author 陈伟华
 */
@Mapper
public interface ColumnMapper extends BaseMapper<ColumnEntity> {
}