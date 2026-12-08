package org.flowengine.im.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.row.ImMessageReadReceipt;
import org.flowengine.im.domain.repository.ImMessageReadReceiptStorePort;
import org.flowengine.im.infrastructure.mapper.ImMessageReadReceiptMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessageReadReceiptPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/** 已读回执端口适配器；原来的 Wrapper 查询固化为语义方法。 */
@Repository
@RequiredArgsConstructor
public class ImMessageReadReceiptStorePortAdapter implements ImMessageReadReceiptStorePort {
    private final ImMessageReadReceiptMapper mapper;

    @Override public ImMessageReadReceipt findByMsgIdAndUserId(String msgId, Long userId) {
        return mapper.selectOne(new LambdaQueryWrapper<ImMessageReadReceiptPO>()
                .eq(ImMessageReadReceiptPO::getMsgId, msgId)
                .eq(ImMessageReadReceiptPO::getUserId, userId)
                .last("LIMIT 1"));
    }
    @Override public List<ImMessageReadReceipt> selectByMsgIds(List<String> msgIds) {
        return mapper.selectByMsgIds(msgIds).stream().map(r -> (ImMessageReadReceipt) r).toList();
    }
    @Override public int insert(ImMessageReadReceipt receipt) { return mapper.insert((ImMessageReadReceiptPO) receipt); }
    @Override public int updateById(ImMessageReadReceipt receipt) { return mapper.updateById((ImMessageReadReceiptPO) receipt); }
    @Override public int deleteByMsgId(String msgId) { return mapper.deleteByMsgId(msgId); }
    @Override public ImMessageReadReceipt create() { return new ImMessageReadReceiptPO(); }
}
