package org.flowengine.infrastructure.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.infrastructure.asset.persistence.CodeSeqPO;

/**
 * 号段 Mapper。20261219-chenweihua：预占使用单个原子 UPDATE，
 * 禁止「先 SELECT current 再 UPDATE」——并发下会产生重号。
 */
@Mapper
public interface CodeSeqMapper extends BaseMapper<CodeSeqPO> {

    @Update("UPDATE fe_asset_code_seq SET current = current + 1, update_time = now() "
            + "WHERE tenant_id = #{tenantId} AND scope_key = #{scopeKey} "
            + "AND del_flag = '0' AND current < #{maxValue}")
    int nextCode(@Param("tenantId") String tenantId,
                 @Param("scopeKey") String scopeKey,
                 @Param("maxValue") long maxValue);

    @Select("SELECT current FROM fe_asset_code_seq "
            + "WHERE tenant_id = #{tenantId} AND scope_key = #{scopeKey} AND del_flag = '0'")
    Long currentValue(@Param("tenantId") String tenantId, @Param("scopeKey") String scopeKey);

    /**
     * 20261219-chenweihua：并发首次建号段用 ON CONFLICT DO NOTHING 而非捕获 DuplicateKeyException。
     * PG 唯一键冲突会把整个事务标记为 aborted，捕获异常后同一事务内的重试 UPDATE 仍会失败；
     * 冲突交给数据库吞掉，事务保持可用，调用方下一轮 UPDATE 自然拿到已建好的号段行。
     */
    @Insert("INSERT INTO fe_asset_code_seq "
            + "(id, tenant_id, scope_key, rule_id, ym, current, max_value, del_flag, revision, create_time) "
            + "VALUES (#{id}, #{tenantId}, #{scopeKey}, #{ruleId}, #{ym}, #{current}, #{maxValue}, "
            + "#{delFlag}, #{revision}, #{createTime}) "
            + "ON CONFLICT (tenant_id, scope_key) WHERE del_flag = '0' DO NOTHING")
    int insertIfAbsent(CodeSeqPO po);
}
