package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.row.ImMessageReadReceipt;

import java.util.List;

/** 已读回执存储端口；查询条件固化为语义方法，避免 MyBatis Wrapper 渗入 domain。 */
public interface ImMessageReadReceiptStorePort {
    ImMessageReadReceipt findByMsgIdAndUserId(String msgId, Long userId);
    List<ImMessageReadReceipt> selectByMsgIds(List<String> msgIds);
    int insert(ImMessageReadReceipt receipt);
    int updateById(ImMessageReadReceipt receipt);
    int deleteByMsgId(String msgId);
    ImMessageReadReceipt create();
}
