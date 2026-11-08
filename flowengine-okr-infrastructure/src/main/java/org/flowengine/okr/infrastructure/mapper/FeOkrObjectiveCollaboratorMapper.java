package org.flowengine.okr.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrObjectiveCollaboratorPO;

/**
 * 20261107-chenweihua
 * OKR 目标协作人 Mapper。纯 CRUD，无非平凡 SQL，不写注解 SQL（规范 §5.7）。
 */
@Mapper
public interface FeOkrObjectiveCollaboratorMapper extends BaseMapper<FeOkrObjectiveCollaboratorPO> {
}
