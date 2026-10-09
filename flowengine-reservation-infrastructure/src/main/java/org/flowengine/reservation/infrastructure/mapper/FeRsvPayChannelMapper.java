package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPayChannelPO;

/**
 * 支付渠道配置 Mapper。
 * 20261007-chenweihua：敏感字段的加解密由实体上的 TypeHandler 声明，本Mapper 不做任何处理。
 *
 * <p>刻意不写 {@code SELECT} 注解 SQL：走selectList 时 MyBatis-Plus 会按实体上的
 * {@code @TableField(typeHandler = ...)} 逐字段套 handler，加密列才能透明解密。
 * 换成手写 SQL 指定 resultMap 时漏掉 typeHandler，密文会原样返回给前端——
 * 那既是数据泄露，也会让「证书路径」显示成一串base64 让人以为配错了。
 */
@Mapper
public interface FeRsvPayChannelMapper extends BaseMapper<FeRsvPayChannelPO> {
}
