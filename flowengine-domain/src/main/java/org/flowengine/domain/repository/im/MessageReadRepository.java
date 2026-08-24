package org.flowengine.domain.repository.im;

import org.flowengine.domain.model.im.aggregate.MessageReadRecord;

import java.util.List;

/**
 * 消息阅读记录仓储接口
 *
 * @author ChenWeihua
 */
public interface MessageReadRepository {

    /**
     * 保存阅读记录
     */
    MessageReadRecord save(MessageReadRecord record);

    /**
     * 根据消息ID查询阅读记录
     */
    List<MessageReadRecord> findByMsgId(String msgId);

    /**
     * 检查用户是否已阅读
     */
    boolean hasRead(String msgId, String userId);

    /**
     * 删除消息的阅读记录
     */
    void deleteByMsgId(String msgId);
}
