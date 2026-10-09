package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFaultCodePO;

import java.util.List;

/**
 * 故障分类树 Mapper。
 * 20261007-chenweihua：祖先链用递归 CTE 一次查完，不在内存里展开整棵树。
 */
@Mapper
public interface FeRsvFaultCodeMapper extends BaseMapper<FeRsvFaultCodePO> {

    /**
     * 递归查询某分类的所有祖先 ID（从根到本级的父节点，不含自身）。
     *
     * <p>用递归 CTE 而非应用层循环向上查：后者每层一次数据库往返，
     * 而「统计要按任一层汇总」这个需求会在聚合查询里反复调用祖先链，
     * 逐层往返会把一次统计拖成几十次查询。
     * CTE 里加 {@code del_flag='0'} 防止把已删除的中间节点跳过——那会让链条断裂，
     * 表现为「明明在三��分类下，却查不到一级分类」。
     *
     * @param id 分类主键
     * @return 祖先 ID 列表，根在前
     */
    @Select("WITH RECURSIVE ancestor AS ("
            + " SELECT id, parent_id, 1 AS depth FROM fe_rsv_fault_code "
            + "  WHERE id = #{id} AND del_flag = '0' "
            + " UNION ALL "
            + " SELECT p.id, p.parent_id, a.depth + 1 FROM fe_rsv_fault_code p "
            + "  JOIN ancestor a ON p.id = a.parent_id "
            + " WHERE p.del_flag = '0' "
            + ") "
            + " SELECT p.id FROM fe_rsv_fault_code p "
            + "  JOIN ancestor a ON p.id = a.parent_id "
            + " WHERE p.id IS NOT NULL "
            + " ORDER BY a.depth DESC")
    List<Long> selectAncestorIds(@Param("id") Long id);
}