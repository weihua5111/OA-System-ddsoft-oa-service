package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.entity.ImMail;
import org.flowengine.im.domain.model.entity.ImMailCompose;
import org.flowengine.im.domain.model.entity.ImMailbox;

import java.util.List;
import java.util.Optional;

/**
 * IM邮件仓储接口
 *
 * @author 陈伟华
 */
public interface ImMailRepository {

    Optional<ImMail> findById(String id);

    List<ImMail> findByUserId(Long userId);

    List<ImMail> findByStatus(Long userId, Integer status);

    long countUnread(Long userId);

    ImMail save(ImMail mail);

    void deleteById(String id);
}
