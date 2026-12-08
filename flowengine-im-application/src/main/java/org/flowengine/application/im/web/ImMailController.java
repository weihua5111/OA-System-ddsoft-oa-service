package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.application.im.service.ImMailService;
import org.flowengine.im.domain.model.entity.ImMail;
import org.flowengine.im.domain.model.entity.ImMailCompose;
import org.flowengine.im.domain.model.entity.ImMailbox;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * IM邮件控制器
 * 迁移自: jeespring iim/MailController/MailBoxController/MailComposeController
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/im/mail")
@RequiredArgsConstructor
@Tag(name = "IM邮件", description = "IM站内邮件管理接口")
public class ImMailController {

    private final ImMailService mailService;

    // ==================== 邮件主表 ====================

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "查询邮件列表", description = "查询所有邮件主表数据")
    public R<List<ImMail>> list() {
        return R.ok(mailService.list());
    }

    @SaCheckLogin
    @GetMapping("/{id}")
    @Operation(summary = "查询邮件详情", description = "根据ID查询邮件详情")
    public R<ImMail> getById(
            @Parameter(description = "邮件ID") @PathVariable Long id) {
        return R.ok(mailService.getById(id));
    }

    @SaCheckLogin
    @PostMapping
    @Operation(summary = "新建邮件", description = "创建新的邮件(草稿)")
    public R<Void> save(@Valid @RequestBody ImMail mail) {
        mailService.save(mail);
        return R.ok("success");
    }

    @SaCheckLogin
    @DeleteMapping("/{id}")
    @Operation(summary = "删除邮件", description = "根据ID删除邮件")
    public R<Void> delete(
            @Parameter(description = "邮件ID") @PathVariable Long id) {
        mailService.delete(id);
        return R.ok("success");
    }

    // ==================== 收件箱 ====================

    @SaCheckLogin
    @GetMapping("/inbox")
    @Operation(summary = "查询收件箱", description = "根据收件人ID查询收件箱列表")
    public R<List<ImMailbox>> inbox(
            @Parameter(description = "收件人ID") @RequestParam Long receiverId) {
        return R.ok(mailService.listInbox(receiverId));
    }

    @SaCheckLogin
    @GetMapping("/inbox/unread")
    @Operation(summary = "查询未读邮件", description = "根据收件人ID查询未读邮件列表")
    public R<List<ImMailbox>> inboxUnread(
            @Parameter(description = "收件人ID") @RequestParam Long receiverId) {
        return R.ok(mailService.listInboxByStatus(receiverId, 0));
    }

    @SaCheckLogin
    @GetMapping("/inbox/count")
    @Operation(summary = "查询未读邮件数", description = "查询收件人未读邮件数量")
    public R<Integer> inboxCount(
            @Parameter(description = "收件人ID") @RequestParam Long receiverId) {
        return R.ok(mailService.countUnread(receiverId));
    }

    @SaCheckLogin
    @PutMapping("/inbox/read/{id}")
    @Operation(summary = "标记已读", description = "将收件箱中的邮件标记为已读")
    public R<Void> markAsRead(
            @Parameter(description = "收件箱记录ID") @PathVariable Long id) {
        mailService.markAsRead(id);
        return R.ok("success");
    }

    @SaCheckLogin
    @DeleteMapping("/inbox/{id}")
    @Operation(summary = "删除收件箱邮件", description = "从收件箱删除邮件")
    public R<Void> deleteInbox(
            @Parameter(description = "收件箱记录ID") @PathVariable Long id) {
        mailService.deleteInbox(id);
        return R.ok("success");
    }

    // ==================== 发件箱 ====================

    @SaCheckLogin
    @GetMapping("/sent")
    @Operation(summary = "查询已发送邮件", description = "根据发件人ID查询已发送的邮件列表")
    public R<List<ImMailCompose>> sent(
            @Parameter(description = "发件人ID") @RequestParam Long senderId) {
        return R.ok(mailService.listSent(senderId));
    }

    @SaCheckLogin
    @GetMapping("/draft")
    @Operation(summary = "查询草稿箱", description = "根据发件人ID查询草稿列表")
    public R<List<ImMailCompose>> draft(
            @Parameter(description = "发件人ID") @RequestParam Long senderId) {
        return R.ok(mailService.listDraft(senderId));
    }

    @SaCheckLogin
    @DeleteMapping("/compose/{id}")
    @Operation(summary = "删除发件记录", description = "从发件箱删除邮件记录")
    public R<Void> deleteCompose(
            @Parameter(description = "发件记录ID") @PathVariable Long id) {
        mailService.deleteCompose(id);
        return R.ok("success");
    }

    // ==================== 发送邮件 ====================

    @SaCheckLogin
    @PostMapping("/send")
    @Operation(summary = "发送邮件", description = "创建邮件并发送给指定收件人，同时写入收件箱")
    public R<Void> send(@RequestBody Map<String, Object> params) {
        ImMail mail = new ImMail();
        mail.setTitle((String) params.get("title"));
        mail.setContent((String) params.get("content"));
        mail.setSenderId(Long.valueOf(String.valueOf(params.get("senderId"))));
        mail.setSenderName((String) params.get("senderName"));

        @SuppressWarnings("unchecked")
        List<Number> receiverIdList = (List<Number>) params.get("receiverIds");
        List<Long> receiverIds = receiverIdList.stream().map(Number::longValue).toList();
        mailService.send(mail, receiverIds);
        return R.ok("success");
    }

    // ==================== 当前用户便捷接口 ====================

    @SaCheckLogin
    @GetMapping("/my/inbox")
    @Operation(summary = "我的收件箱", description = "获取当前登录用户的收件箱列表")
    public R<List<ImMailbox>> myInbox() {
        Long userId = requireCurrentUserId();
        return R.ok(mailService.listInbox(userId));
    }

    @SaCheckLogin
    @GetMapping("/my/inbox/unread")
    @Operation(summary = "我的未读邮件", description = "获取当前登录用户的未读邮件列表")
    public R<List<ImMailbox>> myInboxUnread() {
        Long userId = requireCurrentUserId();
        return R.ok(mailService.listInboxByStatus(userId, 0));
    }

    @SaCheckLogin
    @GetMapping("/my/inbox/count")
    @Operation(summary = "我的未读邮件数", description = "获取当前登录用户的未读邮件数量")
    public R<Integer> myInboxCount() {
        Long userId = requireCurrentUserId();
        return R.ok(mailService.countUnread(userId));
    }

    @SaCheckLogin
    @GetMapping("/my/sent")
    @Operation(summary = "我的发件箱", description = "获取当前登录用户的已发送邮件列表")
    public R<List<ImMailCompose>> mySent() {
        Long userId = requireCurrentUserId();
        return R.ok(mailService.listSent(userId));
    }

    @SaCheckLogin
    @GetMapping("/my/draft")
    @Operation(summary = "我的草稿箱", description = "获取当前登录用户的草稿列表")
    public R<List<ImMailCompose>> myDraft() {
        Long userId = requireCurrentUserId();
        return R.ok(mailService.listDraft(userId));
    }

    /**
     * 取当前登录用户，取不到就 401。
     * <p>
     * /my/* 系列原先直接 {@code LoginHelper.getUserId()}，
     * 而它在登录标识非法时返回 null（LoginHelper 自身注释已写明）。null 传进
     * Service 后的 assertSelf 会判定成「不是本人」→ 抛「无权访问他人的收件箱」，
     * 把<b>身份解析失败</b>误报成<b>越权</b>：用户明明已登录却收到无权提示，
     * 排查时也会被引向错误方向。
     * <p>
     * 另外 Controller 用 LoginHelper、Service 用 ImSecurityUtil，两套解析路径
     * 本身也可能给出不同结果。这里统一由 Controller 校验后传下去。
     */
    private Long requireCurrentUserId() {
        Long userId = requireCurrentUserId();
        if (userId == null) {
            throw new NotLoginException("未登录", StpUtil.getLoginType(), NotLoginException.NOT_TOKEN);
        }
        return userId;
    }
}
