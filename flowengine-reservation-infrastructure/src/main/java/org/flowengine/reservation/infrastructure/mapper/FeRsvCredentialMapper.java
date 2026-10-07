package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.reservation.domain.entity.FeRsvCredential;

/**
 * 数字凭证 Mapper。
 * 20261007-chenweihua：zones 为 jsonb，写入走手写 SQL ::jsonb cast
 * （PG 不接受 varchar 参数直写 jsonb，已在 Portal 落地时实测确认）；
 * 条件更新（rotate/consume/revoke/expire）放 XML，谓词即并发正确性。
 */
@Mapper
public interface FeRsvCredentialMapper extends BaseMapper<FeRsvCredential> {

    int insertWithJsonb(@Param("c") FeRsvCredential credential);

    int updateWithJsonb(@Param("c") FeRsvCredential credential);

    int rotateDynamicToken(@Param("id") Long id, @Param("oldVersion") Integer oldVersion,
                           @Param("newDynamicToken") String newDynamicToken, @Param("newQrUrl") String newQrUrl,
                           @Param("newExpireAt") java.time.LocalDateTime newExpireAt);

    int consumeOnce(@Param("id") Long id, @Param("gateId") Long gateId, @Param("version") Integer version);

    int revoke(@Param("id") Long id, @Param("reason") String reason, @Param("updateBy") Long updateBy,
               @Param("version") Integer version);

    int expireOverdue(@Param("now") java.time.LocalDateTime now);
}
