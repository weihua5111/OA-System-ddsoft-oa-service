package org.flowengine.application.im.service;

import org.flowengine.im.domain.model.entity.ImMail;
import org.flowengine.im.domain.model.entity.ImMailCompose;
import org.flowengine.im.domain.model.entity.ImMailbox;

import java.util.List;

/**
 * IM邮件服务接口
 * <p>
 * DDD Application Layer:
 * - Orchestrates mail operations
 * - Transaction boundaries
 *
 * @author ChenWeihua
 */
public interface ImMailService {

    List<ImMail> list();

    ImMail getById(Long id);

    void save(ImMail mail);

    void delete(Long id);

    List<ImMailbox> listInbox(Long receiverId);

    List<ImMailbox> listInboxByStatus(Long receiverId, Integer status);

    int countUnread(Long receiverId);

    void markAsRead(Long id);

    void deleteInbox(Long id);

    List<ImMailCompose> listSent(Long senderId);

    List<ImMailCompose> listDraft(Long senderId);

    void deleteCompose(Long id);

    void send(ImMail mail, List<Long> receiverIds);
}
