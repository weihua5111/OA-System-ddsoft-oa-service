package org.flowengine.audit.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.audit.infrastructure.dataobject.AuditCodeSeqDO;

/** audit_code_seq 数据访问：条件自增由单条 UPDATE 完成，行锁保证并发编号不重复。 */
@Mapper
public interface AuditCodeSeqMapper extends BaseMapper<AuditCodeSeqDO> {

    @Update("UPDATE audit_code_seq SET current_val = current_val + 1 WHERE code_prefix = #{prefix} AND period = #{period}")
    int bump(@Param("prefix") String prefix, @Param("period") String period);
}