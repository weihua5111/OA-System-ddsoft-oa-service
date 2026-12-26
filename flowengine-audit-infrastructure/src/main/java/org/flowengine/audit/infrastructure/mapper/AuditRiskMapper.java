package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.flowengine.audit.domain.model.stat.CountGroup;
import org.flowengine.audit.domain.model.stat.HeatmapCell;
import org.flowengine.audit.infrastructure.dataobject.AuditRiskDO;

import java.util.List;

/**
 * audit_risk 数据访问。分布/热力图走数据库侧 GROUP BY，避免把全量风险拉进内存聚合。
 * 口径：已取消（CANCELLED）的风险不计入风险总量与分布。
 */
@Mapper
public interface AuditRiskMapper extends BaseMapper<AuditRiskDO> {

    @Select("SELECT dimension AS key_value, COUNT(*) AS cnt FROM audit_risk "
            + "WHERE is_deleted = 0 AND status <> 'CANCELLED' GROUP BY dimension")
    List<CountGroup> countByDimension();

    @Select("SELECT risk_level AS key_value, COUNT(*) AS cnt FROM audit_risk "
            + "WHERE is_deleted = 0 AND status <> 'CANCELLED' GROUP BY risk_level")
    List<CountGroup> countByLevel();

    @Select("SELECT residual_likelihood AS likelihood, residual_impact AS impact, COUNT(*) AS cnt FROM audit_risk "
            + "WHERE is_deleted = 0 AND status <> 'CANCELLED' GROUP BY residual_likelihood, residual_impact")
    List<HeatmapCell> heatmap();
}