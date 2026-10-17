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

    /**
     * 按邮件正文 id 连带软删该邮件的全部发件记录。
     * <p>
     * 20261017-chenweihua：删正文必须同时删发件记录，否则发件箱会残留一条
     * 指向已删正文、点开必然报「邮件不存在」的死链。
     */
    void deleteByMailId(String mailId);
}
