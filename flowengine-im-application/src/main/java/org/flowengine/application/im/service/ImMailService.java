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

    /**
     * 系统通道发信：供定时任务等没有登录上下文的调用方使用。
     * <p>与 {@link #send(ImMail, List)} 的唯一区别是不做登录与发件人身份校验，
     * 发件人固定为系统（senderId=0）。HTTP 接口必须继续走 {@link #send}，
     * 否则等于把「以他人身份发信」的校验绕开。
     */
    void sendBySystem(ImMail mail, List<Long> receiverIds);
}
