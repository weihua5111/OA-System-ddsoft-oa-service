package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.entity.ImMailbox;

import java.util.List;
import java.util.Optional;

/**
 * IM邮件收件箱仓储接口
 *
 * @author 陈伟华
 */
public interface ImMailboxRepository {

    Optional<ImMailbox> findById(String id);

    List<ImMailbox> findByMailId(String mailId);

    /**
     * 该用户是否为这封邮件的收件人，<b>不受收件箱行软删状态影响</b>。
     * <p>
     * 20261017-chenweihua：授权是邮件的固有事实，可见性（是否从收件箱删掉）是用户操作，
     * 两者必须解耦 —— 否则收件人删一次自己的副本就永久失去阅读权。
     */
    boolean isReceiver(String mailId, Long receiverId);

    List<ImMailbox> findByUserId(Long userId);

    List<ImMailbox> findByUserIdAndStatus(Long userId, Integer status);

    ImMailbox save(ImMailbox mailbox);

    void deleteById(String id);

    void deleteByMailId(String mailId);
}
