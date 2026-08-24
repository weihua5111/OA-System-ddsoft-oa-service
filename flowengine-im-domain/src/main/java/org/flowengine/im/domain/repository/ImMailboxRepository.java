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

    List<ImMailbox> findByUserId(Long userId);

    List<ImMailbox> findByUserIdAndStatus(Long userId, Integer status);

    ImMailbox save(ImMailbox mailbox);

    void deleteById(String id);

    void deleteByMailId(String mailId);
}
