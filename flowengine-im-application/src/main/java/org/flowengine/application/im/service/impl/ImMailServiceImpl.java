package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImMailService;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.im.domain.model.entity.ImMail;
import org.flowengine.im.domain.model.entity.ImMailCompose;
import org.flowengine.im.domain.model.entity.ImMailbox;
import org.flowengine.im.domain.repository.ImMailComposeRepository;
import org.flowengine.im.domain.repository.ImMailRepository;
import org.flowengine.im.domain.repository.ImMailboxRepository;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * IM邮件服务实现
 * <p>
 * DDD Application Layer:
 * - Delegates to domain repositories
 * - Transaction management
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImMailServiceImpl implements ImMailService {

    /** 审计字段无法取得登录名时的占位，避免 create_by 落空导致列表页显示空白 */
    private static final String OPERATOR_FALLBACK = "system";

    /** 列表摘要兜底长度：/send 入参契约不含 overview，只能由正文截断生成 */
    private static final int OVERVIEW_MAX_LENGTH = 200;

    /** 系统发件人 ID：im_mail.sender_id 的列默认值就是 0，且无外键，不指向任何 sys_user */
    private static final long SYSTEM_SENDER_ID = 0L;

    private final ImMailRepository mailRepository;
    private final ImMailboxRepository mailboxRepository;
    private final ImMailComposeRepository composeRepository;
    private final ImSecurityUtil securityUtil;
    private final SysUserRepository sysUserRepository;

    @Override
    public List<ImMail> list() {
        // 原实现恒返回 List.of()，/im/mail/list 永远查不到数据。
        // 只返回当前登录用户「发出」的邮件：im_mail 存的是全站邮件正文，
        // 按全表返回等于把所有人的邮件内容开放给任意登录用户；仓储层也没有全表查询方法。
        Long userId = securityUtil.getCurrentUserId();
        List<ImMail> mails = mailRepository.findByUserId(userId);
        log.info("[Mail] List sent mails of current user, userId={}, size={}", userId, mails.size());
        return mails;
    }

    @Override
    public ImMail getById(Long id) {
        // 邮件正文原本对任意登录用户可见。
        // 归属口径＝发件人本人，或 im_mailbox 里仍有该邮件未删收件箱记录的收件人。
        Long userId = requireUserId();
        ImMail mail = mailRepository.findById(String.valueOf(id))
                .orElseThrow(() -> new ServiceException("邮件不存在: id=" + id));

        boolean isSender = mail.getSenderId() != null && mail.getSenderId().equals(userId);
        // 原先用 findByMailId（带 del_flag='0'）判收件人，
        // 把「授权」绑在了「用户是否把邮件从收件箱删了」这个与授权无关的状态上：
        // 收件人删一次自己的副本就永久打不开，发件人删一次邮件更会让全体收件人集体失去阅读权。
        // 改走 isReceiver：只看是不是这封邮件的收件人，与软删标记无关。
        boolean isReceiver = mailboxRepository.isReceiver(String.valueOf(id), userId);
        if (!isSender && !isReceiver) {
            log.warn("[Mail] Read rejected: mailId={}, userId={}, senderId={}", id, userId, mail.getSenderId());
            throw new ServiceException("无权查看该邮件");
        }
        return mail;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void save(ImMail mail) {
        // POST /im/mail 只落 im_mail，而草稿箱读的是 im_mail_compose，
        // 不补这条记录的话草稿箱永远是空的。
        if (mail == null) {
            throw new ServiceException("邮件内容不能为空");
        }
        if (mail.getTitle() == null || mail.getTitle().isBlank()) {
            throw new ServiceException("邮件主题不能为空");
        }
        Long userId = requireUserId();
        if (mail.getSenderId() == null) {
            mail.setSenderId(userId);
        } else if (!mail.getSenderId().equals(userId)) {
            // 防伪造：不能让入参把别人的 userId 写成发件人
            log.warn("[Mail] Save rejected: claimedSenderId={}, userId={}", mail.getSenderId(), userId);
            throw new ServiceException("无权以他人身份创建邮件");
        }
        if (mail.getSenderName() == null || mail.getSenderName().isBlank()) {
            mail.setSenderName(operator());
        }
        if (!ImMail.STATUS_SENT.equals(mail.getStatus()) && !ImMail.STATUS_DRAFT.equals(mail.getStatus())) {
            mail.setStatus(ImMail.STATUS_DRAFT);
        }
        // 本方法语义是「新建」，必须丢弃请求体里的 id。
        // 上面的 senderId 校验只保证"落库的 sender 是我自己"，管不到"更新的是哪一行" ——
        // ImMailRepositoryImpl.save 按 id 是否为 null 分派，而 updateMail 的
        // WHERE 只有 (id = #{id} AND del_flag = '0')、不带 sender_id，
        // 于是传一个他人的 id 就能以自己的名义覆盖对方的标题与正文。
        // 置 null 后固定走 insert，与日历 save() 的同类修复口径一致。
        mail.setId(null);

        LocalDateTime now = LocalDateTime.now();
        String operator = operator();
        mail.setDelFlag(0);
        mail.setCreateBy(operator);
        mail.setCreateTime(now);
        mail.setUpdateBy(operator);
        mail.setUpdateTime(now);
        mailRepository.save(mail);

        ImMailCompose compose = new ImMailCompose();
        compose.setMailId(mail.getId());
        compose.setSenderId(mail.getSenderId());
        compose.setSenderName(mail.getSenderName());
        compose.setTitle(mail.getTitle());
        compose.setOverview(buildOverview(mail));
        // receiverId 留 null：草稿还没定收件人，Mapper 会省略该列并落到表默认值
        boolean sent = ImMail.STATUS_SENT.equals(mail.getStatus());
        compose.setStatus(sent ? ImMailCompose.STATUS_SENT : ImMailCompose.STATUS_DRAFT);
        compose.setReadStatus(ImMailCompose.READ_NO);
        compose.setSendTime(sent ? now : null);
        compose.setDelFlag(0);
        compose.setCreateBy(operator);
        compose.setCreateTime(now);
        compose.setUpdateBy(operator);
        compose.setUpdateTime(now);
        composeRepository.save(compose);
        log.info("[Mail] Saved mail with compose record: mailId={}, senderId={}, status={}, composeId={}",
                mail.getId(), mail.getSenderId(), mail.getStatus(), compose.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        // 原本任意登录用户都能删别人的邮件正文
        Long userId = requireUserId();
        ImMail mail = mailRepository.findById(String.valueOf(id))
                .orElseThrow(() -> new ServiceException("邮件不存在: id=" + id));
        if (mail.getSenderId() == null || !mail.getSenderId().equals(userId)) {
            log.warn("[Mail] Delete rejected: mailId={}, userId={}, senderId={}", id, userId, mail.getSenderId());
            throw new ServiceException("无权删除该邮件");
        }

        mailRepository.deleteById(String.valueOf(id));
        // 连带软删所有收件人的收件箱记录，否则留下指向已删邮件的孤儿行，
        // 收件人侧再取正文会直接查不到邮件
        mailboxRepository.deleteByMailId(String.valueOf(id));
        // 发件记录同样要连带删。
        // 发件箱查询只过滤 compose 自身的 del_flag='0'、不 join im_mail，
        // 不删的话发件箱会留下一条点开必然报「邮件不存在」的死链，且无入口可清。
        composeRepository.deleteByMailId(String.valueOf(id));
        log.info("[Mail] Deleted mail with its inbox/compose rows: mailId={}, userId={}", id, userId);
    }

    @Override
    public List<ImMailbox> listInbox(Long receiverId) {
        // 改走 im_mailbox（按 receiver_id + del_flag 过滤，create_time 倒序）
        assertSelf(receiverId, "收件箱");
        List<ImMailbox> inbox = mailboxRepository.findByUserId(receiverId);
        log.info("[Mail] List inbox, receiverId={}, size={}", receiverId, inbox.size());
        return inbox;
    }

    @Override
    public List<ImMailbox> listInboxByStatus(Long receiverId, Integer status) {
        // status=0 未读 / 1 已读，仓储内部映射为 read_status 字符值
        assertSelf(receiverId, "收件箱");
        List<ImMailbox> inbox = mailboxRepository.findByUserIdAndStatus(receiverId, status);
        log.info("[Mail] List inbox by status, receiverId={}, status={}, size={}",
                receiverId, status, inbox.size());
        return inbox;
    }

    @Override
    public int countUnread(Long receiverId) {
        assertSelf(receiverId, "收件箱");
        log.info("[Mail] Count unread for receiverId={}", receiverId);
        return (int) mailRepository.countUnread(receiverId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAsRead(Long id) {
        // 原实现只有一行日志，没有任何副作用，已读标记永远不生效
        Long userId = requireUserId();
        ImMailbox mailbox = mailboxRepository.findById(String.valueOf(id))
                .orElseThrow(() -> new ServiceException("收件箱邮件不存在: id=" + id));
        assertOwned(mailbox.getReceiverId(), userId, "无权标记他人的邮件为已读");

        if (ImMailbox.READ_YES.equals(mailbox.getReadStatus())) {
            // 重复标记保持幂等，避免把首次阅读时间冲掉
            log.info("[Mail] Mailbox already read, skip update: id={}", id);
            return;
        }

        LocalDateTime now = LocalDateTime.now();
        mailbox.setReadStatus(ImMailbox.READ_YES);
        mailbox.setReadTime(now);
        mailbox.setUpdateBy(operator());
        mailbox.setUpdateTime(now);
        mailboxRepository.save(mailbox);
        log.info("[Mail] Marked as read: mailboxId={}, mailId={}, userId={}", id, mailbox.getMailId(), userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteInbox(Long id) {
        // 原实现只有一行日志；删除走仓储的软删（del_flag 置 1）
        Long userId = requireUserId();
        ImMailbox mailbox = mailboxRepository.findById(String.valueOf(id))
                .orElseThrow(() -> new ServiceException("收件箱邮件不存在: id=" + id));
        assertOwned(mailbox.getReceiverId(), userId, "无权删除他人的收件箱邮件");

        mailboxRepository.deleteById(String.valueOf(id));
        log.info("[Mail] Deleted inbox record: mailboxId={}, mailId={}, userId={}", id, mailbox.getMailId(), userId);
    }

    @Override
    public List<ImMailCompose> listSent(Long senderId) {
        // im_mail_compose.status='1' 为已发送
        assertSelf(senderId, "发件箱");
        List<ImMailCompose> sent = composeRepository.findSentByUserId(senderId);
        log.info("[Mail] List sent records, senderId={}, size={}", senderId, sent.size());
        return sent;
    }

    @Override
    public List<ImMailCompose> listDraft(Long senderId) {
        // im_mail_compose.status='0' 为草稿
        assertSelf(senderId, "草稿箱");
        List<ImMailCompose> drafts = composeRepository.findDraftByUserId(senderId);
        log.info("[Mail] List draft records, senderId={}, size={}", senderId, drafts.size());
        return drafts;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCompose(Long id) {
        // 原实现只有一行日志；删除走仓储的软删（del_flag 置 1）
        Long userId = requireUserId();
        ImMailCompose compose = composeRepository.findById(String.valueOf(id))
                .orElseThrow(() -> new ServiceException("发件记录不存在: id=" + id));
        assertOwned(compose.getSenderId(), userId, "无权删除他人的发件记录");

        composeRepository.deleteById(String.valueOf(id));
        log.info("[Mail] Deleted compose record: composeId={}, mailId={}, userId={}",
                id, compose.getMailId(), userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void send(ImMail mail, List<Long> receiverIds) {
        // 原实现只落 im_mail，从不写 im_mailbox/im_mail_compose，
        // 导致收件箱永久为空、发件箱/草稿箱永久为空，整个站内信模块无意义。
        List<Long> targets = validateSendRequest(mail, receiverIds);

        // 原先只在 senderId 为 null 时回填登录用户，
        // 入参带了别人的 senderId 就直接采纳 —— 邮件会以受害者身份落进 im_mail 和
        // im_mail_compose，凭空出现在对方发件箱里（listSent 按 sender_id 查），可对他人栽赃。
        // save() 已有这道校验，send() 漏了，这里补齐。
        Long userId = requireUserId();
        if (mail.getSenderId() == null) {
            // 发件人缺省取当前登录用户，否则 im_mail_compose.sender_id(NOT NULL) 落空，
            // 且发件箱/删除归属都无从校验
            mail.setSenderId(userId);
        } else if (!mail.getSenderId().equals(userId)) {
            log.warn("[Mail] Send rejected: claimedSenderId={}, userId={}", mail.getSenderId(), userId);
            throw new ServiceException("无权以他人身份发送邮件");
        }
        doSend(mail, targets);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void sendBySystem(ImMail mail, List<Long> receiverIds) {
        // 定时任务线程（schedule-pool-*）没有登录上下文，走 send() 必然被 requireUserId() 拦成
        // 「用户未登录」，P2-11 订阅报表、P2-14 强级别通知的站内邮件因此从未投递成功。
        // 这里只跳过登录/身份校验，入参与落库规则与 send() 完全一致。
        List<Long> targets = validateSendRequest(mail, receiverIds);
        // 发件人固定 0（系统）：收件人是靠 im_mailbox.receiver_id 关联的，
        // 0 号发件人不出现在任何人的发件箱，收件人仍能在收件箱正常看到这封信。
        mail.setSenderId(SYSTEM_SENDER_ID);
        doSend(mail, targets);
    }

    /**
     * 发信公共校验：正文对象、主题、收件人。收件人取去重后的非空集合。
     * <p>send() 与 sendBySystem() 共用，保证两条通道的入参口径一致。
     */
    private List<Long> validateSendRequest(ImMail mail, List<Long> receiverIds) {
        if (mail == null) {
            throw new ServiceException("邮件内容不能为空");
        }
        if (mail.getTitle() == null || mail.getTitle().isBlank()) {
            // im_mail.title 是 NOT NULL，缺主题直接插入会报数据库约束错误，这里给出可读提示
            throw new ServiceException("邮件主题不能为空");
        }
        if (receiverIds == null || receiverIds.isEmpty()) {
            throw new ServiceException("收件人不能为空");
        }
        // 去重：同一收件人重复传入会生成重复的收件箱记录
        List<Long> targets = receiverIds.stream().filter(Objects::nonNull).distinct().toList();
        if (targets.isEmpty()) {
            throw new ServiceException("收件人不能为空");
        }
        return targets;
    }

    /** 落库发信：senderId 由调用方（send/sendBySystem）定好，本方法只负责写三张表。 */
    private void doSend(ImMail mail, List<Long> targets) {
        LocalDateTime now = LocalDateTime.now();
        String operator = operator();

        // 同 save()：发送是新建动作，丢弃入参 id，避免变成对他人正文的 UPDATE
        mail.setId(null);

        if (mail.getSenderName() == null || mail.getSenderName().isBlank()) {
            mail.setSenderName(operator);
        }

        mail.setStatus(ImMail.STATUS_SENT);
        mail.setDelFlag(0);
        mail.setCreateBy(operator);
        mail.setCreateTime(now);
        mail.setUpdateBy(operator);
        mail.setUpdateTime(now);
        // im_mail 主键由 useGeneratedKeys 回填，收件箱/发件记录都要靠它关联邮件正文
        mailRepository.save(mail);

        String overview = buildOverview(mail);
        // 一次性把收件人查出来，避免每个收件人打一次 sys_user
        Map<Long, SysUser> receivers = loadUsers(targets);

        for (Long receiverId : targets) {
            SysUser receiver = receivers.get(receiverId);
            ImMailbox mailbox = new ImMailbox();
            mailbox.setMailId(mail.getId());
            mailbox.setReceiverId(receiverId);
            mailbox.setReceiverName(displayName(receiver));
            // sys_user.avatar 存的是文件 ID，receiver_avatar 是 varchar，
            // 这里存 ID 字符串，前端再走文件接口换 URL
            mailbox.setReceiverAvatar(receiver != null && receiver.getAvatar() != null
                    ? String.valueOf(receiver.getAvatar()) : null);
            // 标题/摘要冗余一份：收件箱列表只按 receiver_id 查，
            // 不带标题前端就得逐条再调 /im/mail/{id}，列表页放大成 N+1 请求
            mailbox.setTitle(mail.getTitle());
            mailbox.setOverview(overview);
            mailbox.setReadStatus(ImMailbox.READ_NO);
            mailbox.setDelFlag(0);
            mailbox.setCreateBy(operator);
            mailbox.setCreateTime(now);
            mailbox.setUpdateBy(operator);
            mailbox.setUpdateTime(now);
            mailboxRepository.save(mailbox);
        }

        ImMailCompose compose = new ImMailCompose();
        compose.setMailId(mail.getId());
        compose.setSenderId(mail.getSenderId());
        compose.setSenderName(mail.getSenderName());
        // 每次发送写一条发件记录，全部收件人存 receiver_ids（逗号分隔），
        // 这样发件箱里一封群发邮件只出现一条
        compose.setReceiverIds(targets.stream().map(String::valueOf).collect(Collectors.joining(",")));
        compose.setTitle(mail.getTitle());
        compose.setOverview(overview);
        // 单收件人才填单数列；群发没有唯一收件人，留 null 由 Mapper 省略该列、落表默认值 0，
        // 不拿「第一个收件人」冒充唯一收件人
        if (targets.size() == 1) {
            compose.setReceiverId(targets.get(0));
            compose.setReceiverName(displayName(receivers.get(targets.get(0))));
        }
        compose.setStatus(ImMailCompose.STATUS_SENT);
        compose.setReadStatus(ImMailCompose.READ_NO);
        compose.setSendTime(now);
        compose.setDelFlag(0);
        compose.setCreateBy(operator);
        compose.setCreateTime(now);
        compose.setUpdateBy(operator);
        compose.setUpdateTime(now);
        composeRepository.save(compose);

        log.info("[Mail] Sent: mailId={}, senderId={}, receiverCount={}, composeId={}",
                mail.getId(), mail.getSenderId(), targets.size(), compose.getId());
    }

    /**
     * 跨用户访问拦截：/im/mail/inbox、/sent 等接口把 receiverId/senderId 暴露成查询参数，
     * 任意登录用户传别人的 ID 就能读到别人的站内信（IDOR）。
     * 这里强制入参与当前登录用户一致；查自己的数据用 /im/mail/my/* 系列即可。
     */
    private void assertSelf(Long claimedUserId, String target) {
        Long userId = requireUserId();
        if (claimedUserId == null || !claimedUserId.equals(userId)) {
            log.warn("[Mail] Cross-user access rejected: target={}, claimed={}, current={}",
                    target, claimedUserId, userId);
            throw new ServiceException("无权访问他人的" + target);
        }
    }

    /**
     * 归属校验：收件箱以 receiver_id、发件记录以 sender_id 判定归属，
     * 防止登录用户操作他人邮件
     */
    private void assertOwned(Long ownerId, Long currentUserId, String message) {
        if (ownerId == null || !ownerId.equals(currentUserId)) {
            log.warn("[Mail] Ownership check failed: ownerId={}, currentUserId={}, msg={}",
                    ownerId, currentUserId, message);
            throw new ServiceException(message);
        }
    }

    /**
     * 列表摘要：优先用 im_mail.overview，没有就按正文去空白后截断兜底。
     * <p>20261017：/send 的入参契约不含 overview，改契约会影响现有前端，
     * 所以在服务端生成；生成规则写死在这里，避免各处口径不一致。
     */
    private String buildOverview(ImMail mail) {
        if (mail.getOverview() != null && !mail.getOverview().isBlank()) {
            return mail.getOverview();
        }
        String content = mail.getContent();
        if (content == null || content.isBlank()) {
            return null;
        }
        String flat = content.replaceAll("\\s+", " ").trim();
        return flat.length() <= OVERVIEW_MAX_LENGTH ? flat : flat.substring(0, OVERVIEW_MAX_LENGTH);
    }

    /**
     * 批量查用户；姓名/头像是展示用信息，查不到不能挡住发信，所以异常降级为空映射。
     */
    private Map<Long, SysUser> loadUsers(List<Long> userIds) {
        try {
            List<String> keys = userIds.stream().map(String::valueOf).toList();
            return sysUserRepository.findByUserIds(keys).stream()
                    .filter(user -> user != null && user.getUserId() != null)
                    .collect(Collectors.toMap(SysUser::getUserId, Function.identity(), (first, second) -> first));
        } catch (Exception e) {
            log.warn("[Mail] Resolve receiver names failed, degrade to empty: {}", e.getMessage());
            return Map.of();
        }
    }

    private String displayName(SysUser user) {
        if (user == null) {
            return null;
        }
        if (user.getNickName() != null && !user.getNickName().isBlank()) {
            return user.getNickName();
        }
        return (user.getUserName() != null && !user.getUserName().isBlank()) ? user.getUserName() : null;
    }

    private Long requireUserId() {
        Long userId = securityUtil.getCurrentUserId();
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }
        return userId;
    }

    private String operator() {
        String username = securityUtil.getCurrentUsername();
        return (username == null || username.isBlank()) ? OPERATOR_FALLBACK : username;
    }
}
