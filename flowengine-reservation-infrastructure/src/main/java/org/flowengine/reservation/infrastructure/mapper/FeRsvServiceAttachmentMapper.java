package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvServiceAttachmentPO;
import org.flowengine.reservation.domain.entity.FeRsvServiceAttachment;

/**
 * FeRsvServiceAttachment 数据访问。
 * 20261007-chenweihua：只继承 BaseMapper，不额外声明方法。
 * MyBatis-Plus 的条件构造器已覆盖本表全部读写形态（含 version 乐观锁条件更新），
 * 再多写一个方法就等于把 SQL 从仓储实现挪到 Mapper，
 * 结果是「del_flag 在哪里过滤」变成两处都能写、两处都可能漏。
 */
public interface FeRsvServiceAttachmentMapper extends BaseMapper<FeRsvServiceAttachmentPO> {
}
