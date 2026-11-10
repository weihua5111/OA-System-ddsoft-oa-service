package org.flowengine.superform.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.notice.application.service.SysNoticeChannelService;
import org.flowengine.superform.domain.model.entity.SuperFormComment;
import org.flowengine.superform.domain.model.entity.SuperFormConfig;
import org.flowengine.superform.domain.model.entity.SuperFormInstance;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceLog;
import org.flowengine.superform.domain.model.entity.SuperFormInstanceShare;
import org.flowengine.superform.domain.repository.SuperFormCommentRepository;
import org.flowengine.superform.domain.repository.SuperFormConfigRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceLogRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceRepository;
import org.flowengine.superform.domain.repository.SuperFormInstanceShareRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 超级表单实例协作应用服务（DDD Application 层）
 * <p>
 * 20261108-chenweihua：承载浏览器批注里的三类协作能力——
 * ① 负责人 / 协作人（谁有权编辑主表表单、谁能评论、谁能增删改各页签自己的数据）；
 * ② 分享（把实例分享给指定人员，被分享人可阅读）；
 * ③ 操作日志与评论。
 * <p>
 * 权限口径集中在这里判定，其它应用服务不再各写一套：
 * <ul>
 *   <li>创建人与负责人：可编辑主表表单、可分享、可改负责人/协作人；</li>
 *   <li>协作人：可评论，且在业务页签只能增删改查**自己创建**的记录；</li>
 *   <li>被分享人：只读。</li>
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SuperFormCollaborationService {

    /** 每页默认条数 */
    private static final int DEFAULT_PAGE_SIZE = 20;

    /** 每页最大条数：分页必须有上限 */
    private static final int MAX_PAGE_SIZE = 200;

    /**
     * 20261109-chenweihua：站内信的通知模块/功能编码。
     * <p>
     * 取「9999 系统消息」这个已启用的模块（fe_oa_notice_module 中 option_type='1' 的行），
     * 这样通知中心的「系统消息」页签能收到；function 同样用 9999，
     * 列表 LEFT JOIN 模块表取名字，不额外注册模块行就不会多出页签。
     */
    private static final String NOTICE_MODULE_CODE = "9999";
    private static final String NOTICE_FUNCTION_CODE = "9999";

    private final SuperFormInstanceRepository instanceRepository;
    private final SuperFormConfigRepository configRepository;
    private final SuperFormInstanceShareRepository shareRepository;
    private final SuperFormInstanceLogRepository logRepository;
    private final SuperFormCommentRepository commentRepository;
    private final SysNoticeChannelService noticeChannelService;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    /* ===================== 权限 ===================== */

    /**
     * 当前用户对某实例的权限。
     * <p>
     * 20261108-chenweihua：权限判定只有一处入口——详情接口把它返回给前端，
     * 前端据此决定「编辑 / 日志 / 分享 / 评论」按钮的显示与可用性，
     * 后端在写操作时也用同一套口径复核一遍，避免只靠前端隐藏。
     */
    public Map<String, Object> permissions(SuperFormInstance instance) {
        String userId = LoginHelper.getUserIdStr();
        boolean isCreator = userId != null && userId.equals(instance.getCreateBy());
        boolean isOwner = userId != null && userId.equals(instance.getOwnerId());
        boolean isCollaborator = collaboratorIds(instance).contains(userId);
        boolean isShared = false;
        if (userId != null) {
            isShared = shareRepository.selectByInstanceAndUser(instance.getId(), userId) != null;
        }
        // 协作人但不是创建人/负责人时，页签里的数据只按「自己创建的」过滤
        boolean onlyOwnData = isCollaborator && !isCreator && !isOwner;

        Map<String, Object> result = new LinkedHashMap<>(8);
        result.put("isCreator", isCreator);
        result.put("isOwner", isOwner);
        result.put("isCollaborator", isCollaborator);
        result.put("isSharedTo", isShared);
        result.put("canEdit", isCreator || isOwner);
        result.put("canComment", isCreator || isOwner || isCollaborator);
        result.put("canShare", isCreator || isOwner);
        result.put("onlyOwnData", onlyOwnData);
        return result;
    }

    /** 取实例并校验其存在 */
    public SuperFormInstance requireInstance(Long instanceId) {
        SuperFormInstance instance = instanceRepository.selectById(instanceId);
        if (instance == null) {
            throw new ServiceException("超级表单实例不存在或已被删除");
        }
        return instance;
    }

    /** 编辑主表表单的权限校验：仅创建人与负责人 */
    public void requireEditable(SuperFormInstance instance) {
        Map<String, Object> permissions = permissions(instance);
        if (!Boolean.TRUE.equals(permissions.get("canEdit"))) {
            throw new ServiceException("只有创建人或负责人可以编辑主表表单");
        }
    }

    /** 评论权限校验：创建人、负责人、协作人 */
    public void requireCommentable(SuperFormInstance instance) {
        Map<String, Object> permissions = permissions(instance);
        if (!Boolean.TRUE.equals(permissions.get("canComment"))) {
            throw new ServiceException("你没有该超级表单实例的评论权限");
        }
    }

    /** 分享 / 改成员的权限校验：仅创建人与负责人 */
    public void requireManageable(SuperFormInstance instance) {
        Map<String, Object> permissions = permissions(instance);
        if (!Boolean.TRUE.equals(permissions.get("canShare"))) {
            throw new ServiceException("只有创建人或负责人可以分享或修改协作人");
        }
    }

    /**
     * 页签数据**新增**权限：创建人、负责人、协作人都可以新增。
     * <p>
     * 20261109-chenweihua：协作人新增的行归自己所有（create_by = 当前用户），
     * 所以允许新增；被分享人只有只读权限，不能往实例里塞数据。
     */
    public void requireRowCreatable(SuperFormInstance instance) {
        Map<String, Object> permissions = permissions(instance);
        if (!Boolean.TRUE.equals(permissions.get("canEdit"))
                && !Boolean.TRUE.equals(permissions.get("isCollaborator"))) {
            throw new ServiceException("你没有该超级表单实例的数据操作权限");
        }
    }

    /**
     * 页签数据**修改/删除**权限。
     * <p>
     * 20261109-chenweihua：创建人与负责人可以改任意行；协作人只能改**自己创建**的行
     * （与详情页「协作人只看自己的数据」口径一致）；其余角色（被分享人等）一律拒绝。
     *
     * @param rowCreatorId 目标行的创建人；新增场景传 null（此时只校验能不能新增）
     */
    public void requireRowWritable(SuperFormInstance instance, String rowCreatorId) {
        Map<String, Object> permissions = permissions(instance);
        if (Boolean.TRUE.equals(permissions.get("canEdit"))) {
            return;
        }
        if (Boolean.TRUE.equals(permissions.get("isCollaborator"))) {
            String userId = LoginHelper.getUserIdStr();
            if (rowCreatorId != null && userId != null && userId.equals(rowCreatorId)) {
                return;
            }
            throw new ServiceException("协作人只能修改自己创建的数据");
        }
        throw new ServiceException("你没有该超级表单实例的数据操作权限");
    }

    /* ===================== 负责人 / 协作人 ===================== */

    /**
     * 更新负责人与协作人。
     * <p>
     * 20261108-chenweihua：负责人与协作人都是**实例级**的（不是配置级）——
     * 同一份配置下的每个实例可以有自己的负责人与协作人。
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateMembers(Long instanceId, String ownerId, List<String> collaboratorIds) {
        SuperFormInstance instance = requireInstance(instanceId);
        requireManageable(instance);
        if (StringUtils.isNotBlank(ownerId)) {
            instance.setOwnerId(ownerId.trim());
        }
        if (collaboratorIds != null) {
            instance.setCollaboratorIds(joinIds(collaboratorIds));
        }
        instance.setUpdateBy(LoginHelper.getUserIdStr())
                .setUpdateTime(LocalDateTime.now());
        instanceRepository.updateById(instance);
        writeLog(instanceId, "update", "instance", String.valueOf(instanceId), instance.getTitle(),
                "调整负责人/协作人");
    }

    /** 实例的协作人集合 */
    public Set<String> collaboratorIds(SuperFormInstance instance) {
        if (instance == null || StringUtils.isBlank(instance.getCollaboratorIds())) {
            return Set.of();
        }
        return Arrays.stream(instance.getCollaboratorIds().split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /* ===================== 分享 ===================== */

    /** 分享记录列表（含分享人姓名） */
    public List<Map<String, Object>> shares(Long instanceId) {
        requireInstance(instanceId);
        List<SuperFormInstanceShare> shares = shareRepository.selectByInstanceId(instanceId);
        Map<String, String> names = userNames(shares.stream()
                .map(SuperFormInstanceShare::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        Map<String, String> sharedByNames = userNames(shares.stream()
                .map(SuperFormInstanceShare::getSharedBy)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        List<Map<String, Object>> rows = new ArrayList<>(shares.size());
        for (SuperFormInstanceShare share : shares) {
            Map<String, Object> row = new LinkedHashMap<>(8);
            row.put("userId", share.getUserId());
            row.put("userName", names.getOrDefault(share.getUserId(), share.getUserId()));
            row.put("sharedBy", share.getSharedBy());
            row.put("sharedByName", sharedByNames.getOrDefault(share.getSharedBy(), share.getSharedBy()));
            row.put("createTime", share.getCreateTime());
            rows.add(row);
        }
        return rows;
    }

    /**
     * 分享实例给指定人员。
     * <p>
     * 20261108-chenweihua：已分享过的人不重复插入（表上有唯一约束，
     * 直接插会撞约束报错），这里先查再插。
     * <p>
     * 20261109-chenweihua：新增分享成功的人要发通知（站内信 + IM），
     * 文案「张三把XXX分享给你，请查收。」，点击消息进实例详情页。
     * 只有**本次真正新增**的分享对象才通知 —— 已经分享过的人重复分享不算新事件，
     * 否则每次点「添加人员」都会把老同事再骚扰一遍。
     */
    @Transactional(rollbackFor = Exception.class)
    public void share(Long instanceId, List<String> userIds) {
        SuperFormInstance instance = requireInstance(instanceId);
        requireManageable(instance);
        if (userIds == null || userIds.isEmpty()) {
            throw new ServiceException("请选择要分享的人员");
        }
        String operator = LoginHelper.getUserIdStr();
        List<String> newlyShared = new ArrayList<>(userIds.size());
        for (String rawUserId : userIds) {
            if (StringUtils.isBlank(rawUserId)) {
                continue;
            }
            String userId = rawUserId.trim();
            if (userId.equals(operator)) {
                continue;
            }
            if (shareRepository.selectByInstanceAndUser(instanceId, userId) != null) {
                continue;
            }
            SuperFormInstanceShare share = new SuperFormInstanceShare()
                    .setInstanceId(instanceId)
                    .setUserId(userId)
                    .setSharedBy(operator)
                    .setCreateTime(LocalDateTime.now())
                    .setDelFlag("0");
            shareRepository.insert(share);
            newlyShared.add(userId);
        }
        writeLog(instanceId, "share", "instance", String.valueOf(instanceId), instance.getTitle(),
                "分享给：" + joinIds(userIds));
        if (!newlyShared.isEmpty()) {
            sendShareNotice(instance, newlyShared, operator);
        }
    }

    /**
     * 20261109-chenweihua：给新分享的人发通知。
     * <p>
     * 文案：{分享人姓名}把{超级表单名}分享给你，请查收。
     * 点击跳实例详情页（contentUrl），前端用新窗口打开。
     * <p>
     * 20261110-chenweihua：两处加固（审计项 B/C）。
     * <ol>
     *   <li><b>事务提交后再投递</b>：原来在 share() 的事务里直接发通知，
     *       分享事务一旦回滚，通知却已经发出去 —— 接收人点进详情页却看不到实例，
     *       像是被"骗"了一次。现在挂到 afterCommit 上：回滚就不发。</li>
     *   <li><b>失败要留痕</b>：原来整个 for 循环包在一个 try 里，
     *       第一个接收人失败后面的人全收不到，而且只记 warn、事后没人知道。
     *       现在逐个接收人单独兜底，失败记 ERROR 并写一条操作日志，
     *       运维能在实例日志里看到"通知发送失败"。</li>
     * </ol>
     */
    private void sendShareNotice(SuperFormInstance instance, List<String> userIds, String operator) {
        // 文案在注册回调前算好：回调执行时不该再去依赖登录上下文
        SuperFormConfig config = configRepository.selectById(instance.getConfigId());
        String configName = config != null && StringUtils.isNotBlank(config.getConfigName())
                ? config.getConfigName()
                : instance.getTitle();
        String content = operatorName() + "把" + configName + "分享给你，请查收。";
        String contentUrl = "/super-form-instance/detail?id=" + instance.getId();
        Runnable dispatch = () -> {
            for (String userId : userIds) {
                try {
                    noticeChannelService.send(content, contentUrl, userId, operator,
                            NOTICE_MODULE_CODE, NOTICE_FUNCTION_CODE, configName);
                } catch (Exception e) {
                    log.error("[SuperFormCollab] 分享通知发送失败, instanceId={}, userId={}",
                            instance.getId(), userId, e);
                    writeLog(instance.getId(), "share_notice_failed", "instance",
                            String.valueOf(instance.getId()), instance.getTitle(),
                            "通知发送失败：" + userId);
                }
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch.run();
                }
            });
        } else {
            // 不在事务里（如被非事务方法直接调用）就当场发
            dispatch.run();
        }
    }

    /** 取消分享 */
    @Transactional(rollbackFor = Exception.class)
    public void unshare(Long instanceId, String userId) {
        SuperFormInstance instance = requireInstance(instanceId);
        requireManageable(instance);
        if (StringUtils.isBlank(userId)) {
            throw new ServiceException("请选择要取消分享的人员");
        }
        shareRepository.deleteByInstanceAndUser(instanceId, userId.trim());
        writeLog(instanceId, "share", "instance", String.valueOf(instanceId), instance.getTitle(),
                "取消分享：" + userId.trim());
    }

    /* ===================== 操作日志 ===================== */

    /**
     * 写一条操作日志。
     * <p>
     * 20261108-chenweihua：日志写失败不能影响主流程（例如详情页打开），
     * 所以这里吞掉异常只记 warn。
     */
    public void writeLog(Long instanceId, String action, String targetType, String targetId,
                         String targetName, String detail) {
        try {
            SuperFormInstanceLog entity = new SuperFormInstanceLog()
                    .setInstanceId(instanceId)
                    .setAction(action)
                    .setTargetType(targetType == null ? "instance" : targetType)
                    .setTargetId(targetId)
                    .setTargetName(targetName)
                    .setDetail(detail)
                    .setOperatorId(LoginHelper.getUserIdStr())
                    .setOperatorName(operatorName())
                    .setCreateTime(LocalDateTime.now());
            logRepository.insert(entity);
        } catch (Exception e) {
            log.warn("[SuperFormCollab] 写操作日志失败, instanceId={}", instanceId, e);
        }
    }

    /** 操作日志分页 */
    public Map<String, Object> logs(Long instanceId, Integer pageNum, Integer pageSize) {
        requireInstance(instanceId);
        int safePage = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int safeSize = pageSize == null || pageSize < 1 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        long total = logRepository.countByInstanceId(instanceId);
        List<SuperFormInstanceLog> logs = logRepository.selectPageByInstanceId(
                (safePage - 1) * safeSize, safeSize, instanceId);
        Map<String, String> operatorNames = userNames(logs.stream()
                .map(SuperFormInstanceLog::getOperatorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));
        List<Map<String, Object>> rows = new ArrayList<>(logs.size());
        for (SuperFormInstanceLog entity : logs) {
            Map<String, Object> row = new LinkedHashMap<>(10);
            row.put("id", String.valueOf(entity.getId()));
            row.put("action", entity.getAction());
            row.put("actionName", actionName(entity.getAction()));
            row.put("targetType", entity.getTargetType());
            row.put("targetTypeName", targetTypeName(entity.getTargetType()));
            row.put("targetId", entity.getTargetId());
            row.put("targetName", entity.getTargetName());
            row.put("detail", entity.getDetail());
            row.put("operatorId", entity.getOperatorId());
            row.put("operatorName", operatorNames.getOrDefault(entity.getOperatorId(),
                    entity.getOperatorName()));
            row.put("createTime", entity.getCreateTime());
            rows.add(row);
        }
        Map<String, Object> result = new LinkedHashMap<>(4);
        result.put("rows", rows);
        result.put("total", total);
        return result;
    }

    /* ===================== 评论 ===================== */

    /** 评论列表 */
    public List<Map<String, Object>> comments(Long instanceId) {
        requireInstance(instanceId);
        List<SuperFormComment> comments = commentRepository.selectByInstanceId(instanceId);
        List<Map<String, Object>> rows = new ArrayList<>(comments.size());
        for (SuperFormComment comment : comments) {
            Map<String, Object> row = new LinkedHashMap<>(10);
            row.put("id", String.valueOf(comment.getId()));
            row.put("content", comment.getContent());
            row.put("mentionIds", splitToList(comment.getMentionIds()));
            row.put("mentionNames", splitToList(comment.getMentionNames()));
            row.put("attachments", parseAttachments(comment.getAttachments()));
            row.put("tag", comment.getTag());
            row.put("createBy", comment.getCreateBy());
            row.put("createName", comment.getCreateName());
            row.put("createTime", comment.getCreateTime());
            rows.add(row);
        }
        return rows;
    }

    /** 发表评论 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createComment(Long instanceId, String content, List<String> mentionIds,
                                             List<String> mentionNames, List<Map<String, Object>> attachments,
                                             String tag) {
        SuperFormInstance instance = requireInstance(instanceId);
        requireCommentable(instance);
        SuperFormConfig config = configRepository.selectById(instance.getConfigId());
        if (config != null && "0".equals(config.getCommentEnabled())) {
            throw new ServiceException("该超级表单配置未开启评论");
        }
        if (StringUtils.isBlank(content)) {
            throw new ServiceException("评论内容不能为空");
        }
        // 20261108-chenweihua：前端只传 @人员 的 ID 时，姓名在这里按 sys_user 补齐，
        //   免得评论详情里只能显示一串数字。
        List<String> resolvedNames = mentionNames;
        if ((resolvedNames == null || resolvedNames.isEmpty()) && mentionIds != null && !mentionIds.isEmpty()) {
            Map<String, String> names = userNames(new LinkedHashSet<>(mentionIds));
            resolvedNames = mentionIds.stream()
                    .map(id -> names.getOrDefault(id, id))
                    .toList();
        }
        SuperFormComment comment = new SuperFormComment()
                .setInstanceId(instanceId)
                .setContent(content.trim())
                .setMentionIds(joinIds(mentionIds))
                .setMentionNames(joinIds(resolvedNames))
                .setAttachments(writeAttachments(attachments))
                .setTag(StringUtils.isBlank(tag) ? "" : tag.trim())
                .setCreateBy(LoginHelper.getUserIdStr())
                .setCreateName(operatorName())
                .setCreateTime(LocalDateTime.now())
                .setDelFlag("0");
        commentRepository.insert(comment);
        writeLog(instanceId, "create", "comment", String.valueOf(comment.getId()), null, "发表评论");
        return commentsOfOne(comment);
    }

    /** 删除评论：只能删自己的 */
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long instanceId, Long commentId) {
        requireInstance(instanceId);
        SuperFormComment comment = commentRepository.selectById(commentId);
        if (comment == null || !Objects.equals(comment.getInstanceId(), instanceId)) {
            throw new ServiceException("评论不存在或已被删除");
        }
        if (!Objects.equals(comment.getCreateBy(), LoginHelper.getUserIdStr())) {
            throw new ServiceException("只能删除自己的评论");
        }
        commentRepository.deleteById(commentId);
    }

    /** 单条评论转成前端要的形状（与列表元素保持同一套字段） */
    private Map<String, Object> commentsOfOne(SuperFormComment comment) {
        Map<String, Object> row = new LinkedHashMap<>(10);
        row.put("id", String.valueOf(comment.getId()));
        row.put("content", comment.getContent());
        row.put("mentionIds", splitToList(comment.getMentionIds()));
        row.put("mentionNames", splitToList(comment.getMentionNames()));
        row.put("attachments", parseAttachments(comment.getAttachments()));
        row.put("tag", comment.getTag());
        row.put("createBy", comment.getCreateBy());
        row.put("createName", comment.getCreateName());
        row.put("createTime", comment.getCreateTime());
        return row;
    }

    /* ===================== 工具方法 ===================== */

    /** ID 列表拼成逗号分隔字符串（去空白、去空项） */
    private String joinIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return "";
        }
        return ids.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .collect(Collectors.joining(","));
    }

    /** 逗号分隔字符串拆成列表 */
    private List<String> splitToList(String text) {
        if (StringUtils.isBlank(text)) {
            return List.of();
        }
        return Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList();
    }

    /** 附件 JSON 文本 → 列表（解析失败按空处理，不能让一条脏数据把整个评论区打挂） */
    private List<Map<String, Object>> parseAttachments(String text) {
        if (StringUtils.isBlank(text)) {
            return List.of();
        }
        try {
            return objectMapperReadValue(text);
        } catch (Exception e) {
            log.warn("[SuperFormCollab] 附件 JSON 解析失败, 按空处理", e);
            return List.of();
        }
    }

    /** 附件列表 → JSON 文本 */
    private String writeAttachments(List<Map<String, Object>> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return "";
        }
        try {
            return objectMapperWriteValue(attachments);
        } catch (Exception e) {
            log.warn("[SuperFormCollab] 附件 JSON 序列化失败, 按空处理", e);
            return "";
        }
    }

    /**
     * 批量取用户昵称
     * <p>
     * 20261108-chenweihua：sys_user.user_id 是 bigint，而分享表/日志表存的是 varchar 用户 ID，
     * 直接把字符串 ID 绑进 IN 会让 PG 报「operator does not exist: bigint = character varying」
     * （被 Spring 包装成 BadSqlGrammarException）。这里先转成 Long 再绑定，
     * 顺便跳过雪花 ID 之外的脏值，避免一条脏数据把整个详情页打挂。
     */
    private Map<String, String> userNames(Set<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = userIds.stream()
                .filter(Objects::nonNull)
                .map(SuperFormCollaborationService::parseUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        String placeholders = String.join(",", ids.stream().map(id -> "?").toList());
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT user_id, nick_name FROM sys_user WHERE del_flag = '0' AND user_id IN (" + placeholders + ")",
                ids.toArray());
        Map<String, String> names = new LinkedHashMap<>(rows.size());
        for (Map<String, Object> row : rows) {
            String userId = Objects.toString(row.get("user_id"), "");
            String nickName = Objects.toString(row.get("nick_name"), "");
            if (!userId.isEmpty()) {
                names.put(userId, nickName.isEmpty() ? userId : nickName);
            }
        }
        return names;
    }

    /**
     * 用户 ID 字符串转 Long。
     * <p>
     * 20261108-chenweihua：sys_user.user_id 是 bigint，分享表里的历史字符串 ID 只要不是纯数字
     * 就不可能命中任何用户，直接返回 null 让调用方跳过，不让 PG 抛语法错误。
     */
    private static Long parseUserId(String raw) {
        if (StringUtils.isBlank(raw)) {
            return null;
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            log.warn("[SuperFormCollab] 忽略非数字用户ID: {}", raw);
            return null;
        }
    }

    /** 当前操作人显示名（取不到昵称就退回登录名） */
    private String operatorName() {
        String nickName = LoginHelper.getNickName();
        if (StringUtils.isNotBlank(nickName)) {
            return nickName;
        }
        String username = LoginHelper.getUsername();
        return StringUtils.isNotBlank(username) ? username : LoginHelper.getUserIdStr();
    }

    /** 操作类型显示名 */
    private String actionName(String action) {
        if (action == null) {
            return "操作";
        }
        return switch (action) {
            case "create" -> "新建";
            case "update" -> "编辑";
            case "delete" -> "删除";
            case "view" -> "访问";
            case "share" -> "分享";
            // 20261110-chenweihua：通知投递失败也留一条痕，运维能查到"发了但没送到"
            case "share_notice_failed" -> "通知失败";
            default -> action;
        };
    }

    /** 操作对象类型显示名 */
    private String targetTypeName(String targetType) {
        if (targetType == null) {
            return "实例";
        }
        return switch (targetType) {
            case "main" -> "主表表单";
            case "record" -> "业务记录";
            case "table" -> "表格数据";
            case "comment" -> "评论";
            default -> "实例";
        };
    }

    /* ===================== JSON 辅助 ===================== */

    /** 读取 JSON 数组为附件列表 */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> objectMapperReadValue(String text) throws Exception {
        Object value = objectMapper.readValue(text, List.class);
        return value == null ? List.of() : (List<Map<String, Object>>) value;
    }

    /** 序列化附件列表为 JSON 文本 */
    private String objectMapperWriteValue(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
