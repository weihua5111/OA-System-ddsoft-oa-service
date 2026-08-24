package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.entity.ImMailCompose;

import java.util.List;
import java.util.Optional;

/**
 * IM邮件草稿/发送记录仓储接口
 *
 * @author 陈伟华
 */
public interface ImMailComposeRepository {

    Optional<ImMailCompose> findById(String id);

    List<ImMailCompose> findByUserId(Long userId);

    List<ImMailCompose> findDraftByUserId(Long userId);

    List<ImMailCompose> findSentByUserId(Long userId);

    ImMailCompose save(ImMailCompose compose);

    void deleteById(String id);
}
