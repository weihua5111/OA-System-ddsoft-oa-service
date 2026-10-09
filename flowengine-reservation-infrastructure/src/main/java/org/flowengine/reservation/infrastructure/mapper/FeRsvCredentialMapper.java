package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.reservation.infrastructure.persistence.FeRsvCredentialPO;

/**
 * 数字凭证 Mapper。
 * 20261009-chenweihua：zones 是 jsonb 列，原先 insert/update 走手写 XML 加 {@code ::jsonb} cast；
 * 现改由 PO 上的 {@code @TableField(typeHandler = JsonbTypeHandler.class)} 处理，写路径回到 BaseMapper。
 *
 * <p><b>条件更新为何仍在 XML（规范 §5.7 的显式例外）</b>：四条语句统一带
 * {@code version = version + 1}（库内原子自增）与状态谓词，谓词即并发正确性——
 * rotate 防旧码复活、consumeOnce 防重复核销、revoke 闭合乐观锁链。
 * LambdaUpdateWrapper 无「列自增」表达：退化成 {@code setSql("version = version + 1")} 仍是裸 SQL，
 * 退化成 {@code set(version, oldVersion + 1)} 则把「自增」与上一行的 version 谓词隐式耦合，
 * 一旦有人删掉谓词就会静默写入过期版本号。此处保留 XML 更安全，故作为例外记录。
 */
@Mapper
public interface FeRsvCredentialMapper extends BaseMapper<FeRsvCredentialPO> {

    int rotateDynamicToken(@Param("id") Long id, @Param("oldVersion") Integer oldVersion,
                           @Param("newDynamicToken") String newDynamicToken, @Param("newQrUrl") String newQrUrl,
                           @Param("newExpireAt") java.time.LocalDateTime newExpireAt);

    int consumeOnce(@Param("id") Long id, @Param("gateId") Long gateId, @Param("version") Integer version);

    int revoke(@Param("id") Long id, @Param("reason") String reason, @Param("updateBy") Long updateBy,
               @Param("version") Integer version);

    int expireOverdue(@Param("now") java.time.LocalDateTime now);
}
