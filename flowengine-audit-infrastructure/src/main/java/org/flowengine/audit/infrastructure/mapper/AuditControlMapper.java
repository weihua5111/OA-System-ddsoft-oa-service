package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.infrastructure.dataobject.AuditControlDO;

import java.util.List;

/** audit_control 数据访问。分布口径：已失效（INVALID）的控制不计入。 */
@Mapper
public interface AuditControlMapper extends BaseMapper<AuditControlDO> {

    @Select("SELECT control_mode AS key_value, COUNT(*) AS cnt FROM audit_control "
            + "WHERE is_deleted = 0 AND status <> 'INVALID' GROUP BY control_mode")
    List<CountGroup> countByMode();

    @Select("SELECT operating_effectiveness AS key_value, COUNT(*) AS cnt FROM audit_control "
            + "WHERE is_deleted = 0 AND status <> 'INVALID' GROUP BY operating_effectiveness")
    List<CountGroup> countByEffectiveness();
}