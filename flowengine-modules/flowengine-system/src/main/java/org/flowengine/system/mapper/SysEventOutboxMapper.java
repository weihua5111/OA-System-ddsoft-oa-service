package org.flowengine.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.flowengine.system.domain.SysEventOutbox;

import java.time.LocalDateTime;
import java.util.List;

public interface SysEventOutboxMapper extends BaseMapper<SysEventOutbox> {

    /** D3 专用：payload 列为 jsonb，显式 CAST 避免 varchar/jsonb 类型不匹配。 */
    @org.apache.ibatis.annotations.Options(useGeneratedKeys = true, keyProperty = "outboxId")
    @Insert("INSERT INTO sys_event_outbox (tenant_id, event_id, event_type, event_version, "
            + "aggregate_type, aggregate_id, payload, correlation_id, status, retry_count, created_at) "
            + "VALUES (#{tenantId}, #{eventId}, #{eventType}, #{eventVersion}, #{aggregateType}, "
            + "#{aggregateId}, CAST(#{payload} AS jsonb), #{correlationId}, #{status}, #{retryCount}, #{createdAt})")
    int insertJsonb(SysEventOutbox event);

    /** FOR UPDATE SKIP LOCKED 抢占待投递事件，多实例并发不重复消费。 */
    @Select("SELECT outbox_id, tenant_id, event_id, event_type, event_version, aggregate_type, "
            + "aggregate_id, payload, correlation_id, status, retry_count, last_error, created_at, published_at "
            + "FROM sys_event_outbox WHERE status = 'NEW' OR (status = 'FAILED' AND retry_count < #{maxRetry}) "
            + "ORDER BY created_at LIMIT #{limit} FOR UPDATE SKIP LOCKED")
    List<SysEventOutbox> selectDueForDispatch(@Param("limit") int limit, @Param("maxRetry") int maxRetry);

    @Update("UPDATE sys_event_outbox SET status = 'PUBLISHED', published_at = #{at} WHERE outbox_id = #{id}")
    int markPublished(@Param("id") Long id, @Param("at") LocalDateTime at);

    @Update("UPDATE sys_event_outbox SET status = CASE WHEN retry_count + 1 >= #{maxRetry} THEN 'DEAD' ELSE 'FAILED' END, "
            + "retry_count = retry_count + 1, last_error = #{error} WHERE outbox_id = #{id}")
    int markFailed(@Param("id") Long id, @Param("error") String error, @Param("maxRetry") int maxRetry);
}
