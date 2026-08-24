package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImMailService;
import org.flowengine.im.domain.model.entity.ImMail;
import org.flowengine.im.domain.model.entity.ImMailCompose;
import org.flowengine.im.domain.model.entity.ImMailbox;
import org.flowengine.im.domain.repository.ImMailComposeRepository;
import org.flowengine.im.domain.repository.ImMailRepository;
import org.flowengine.im.domain.repository.ImMailboxRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * IM邮件服务实现
 * <p>
 * DDD Application Layer:
 * - Delegates to domain repositories
 * - Transaction management
 *
 * @author ChenWeihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMailServiceImpl implements ImMailService {

    private final ImMailRepository mailRepository;
    private final ImMailboxRepository mailboxRepository;
    private final ImMailComposeRepository composeRepository;

    @Override
    public List<ImMail> list() {
        log.info("[Mail] List all mails");
        return List.of();
    }

    @Override
    public ImMail getById(Long id) {
        log.info("[Mail] Get mail by id={}", id);
        return mailRepository.findById(String.valueOf(id)).orElse(null);
    }

    @Override
    public void save(ImMail mail) {
        log.info("[Mail] Save mail: title={}", mail.getTitle());
        mailRepository.save(mail);
    }

    @Override
    public void delete(Long id) {
        log.info("[Mail] Delete mail id={}", id);
        mailRepository.deleteById(String.valueOf(id));
    }

    @Override
    public List<ImMailbox> listInbox(Long receiverId) {
        log.info("[Mail] List inbox for receiverId={}", receiverId);
        return List.of();
    }

    @Override
    public List<ImMailbox> listInboxByStatus(Long receiverId, Integer status) {
        log.info("[Mail] List inbox for receiverId={}, status={}", receiverId, status);
        return List.of();
    }

    @Override
    public int countUnread(Long receiverId) {
        log.info("[Mail] Count unread for receiverId={}", receiverId);
        return (int) mailRepository.countUnread(receiverId);
    }

    @Override
    public void markAsRead(Long id) {
        log.info("[Mail] Mark as read id={}", id);
    }

    @Override
    public void deleteInbox(Long id) {
        log.info("[Mail] Delete inbox id={}", id);
    }

    @Override
    public List<ImMailCompose> listSent(Long senderId) {
        log.info("[Mail] List sent for senderId={}", senderId);
        return List.of();
    }

    @Override
    public List<ImMailCompose> listDraft(Long senderId) {
        log.info("[Mail] List draft for senderId={}", senderId);
        return List.of();
    }

    @Override
    public void deleteCompose(Long id) {
        log.info("[Mail] Delete compose id={}", id);
    }

    @Override
    public void send(ImMail mail, List<Long> receiverIds) {
        log.info("[Mail] Send mail to {} recipients", receiverIds.size());
        mail.setStatus(ImMail.STATUS_SENT);
        mailRepository.save(mail);
    }
}
