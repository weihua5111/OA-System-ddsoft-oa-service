package org.flowengine.infrastructure.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.flowengine.infrastructure.asset.persistence.GroupItemPO;

import java.util.List;
import java.util.Map;

@Mapper
public interface GroupItemMapper extends BaseMapper<GroupItemPO> {

    /** 一次聚合所有资产组的成员数，避免按组逐条 count 造成 N+1 */
    @Select("<script>SELECT group_id AS groupId, COUNT(*) AS cnt FROM fe_asset_group_item "
            + "WHERE del_flag = '0' AND tenant_id = #{tenantId} "
            + "AND group_id IN <foreach collection='groupIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> "
            + "GROUP BY group_id</script>")
    List<Map<String, Object>> countByGroupIds(@Param("tenantId") String tenantId,
                                              @Param("groupIds") List<Long> groupIds);
}
