package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.GroupFileDTO;
import org.flowengine.application.im.dto.GroupFilePageDTO;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.filemanager.application.filemanager.dto.FeFileUploadDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.filemanager.application.filemanager.service.FeFileQueryService;
import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.domain.repository.GroupRepository;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.im.domain.repository.ImMessageRepository;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.springframework.stereotype.Service;

import java.io.File;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 群文件服务。
 *
 * <p>：群聊里发送的图片、视频、文件在作为聊天消息落库时，
 * 如果该群绑定了「群文件夹」（{@code im_group.folder_id}），就把同一份物理文件登记到
 * 文件管理模块 {@code fe_file_manager} 的该目录下，形成可浏览的「群文件」。
 *
 * <p>权限模型：群文件不做“每个成员一条文件授权”的静态快照，而是以「当前用户是否群成员」
 * 动态判定。这样后入群成员能看到历史文件、退群/被踢成员立即失去访问权，
 * 同时避免一条文件消息给几百个成员各写一条授权记录。
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImGroupFileService {

    /** 需要归档的消息内容类型：1=图片，2=文件，4=视频，与 ImMessageApplicationServiceImpl 的口径一致 */
    private static final Set<Integer> ARCHIVE_CONTENT_TYPES = Set.of(1, 2, 4);

    /** 无原始文件名时生成的默认名时间戳格式 */
    private static final DateTimeFormatter NAME_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final GroupRepository groupRepository;
    private final ImGroupMemberRepository memberRepository;
    private final ImMessageRepository messageRepository;
    private final FeFileOperationService fileOperationService;
    private final FeFileQueryService fileQueryService;
    private final ImSecurityPort securityUtil;

    /**
     * 归档一条群聊消息的附件到群文件夹。
     *
     * @param contentType 消息内容类型（1=图片，2=文件，4=视频）
     * @param groupId     群 ID
     * @param fileName    原始文件名，图片/视频可能为空
     * @param fileUrl     附件相对地址，如 {@code /im/2026-11/xxx.png}
     * @param fileSize    文件大小（字节）
     * @param userId      发送人用户 ID
     * @param userName    发送人姓名
     */
    public void archive(Integer contentType, String groupId, String fileName, String fileUrl,
                        Long fileSize, String userId, String userName) {
        // 只有图片/文件/视频才有归档意义；文本、语音等消息直接跳过
        if (contentType == null || !ARCHIVE_CONTENT_TYPES.contains(contentType)
                || isBlank(groupId) || isBlank(fileUrl) || isBlank(userId)) {
            return;
        }
        try {
            ImGroup group = groupRepository.findById(groupId).orElse(null);
            // 群不存在或建群时没有选择群文件夹，无需归档
            if (group == null || isBlank(group.getFolderId())) {
                return;
            }
            Long fileId = archiveSingle(group, contentType, fileName, fileUrl, fileSize, userId, userName);
            log.info("[GroupFile] 群聊文件已归档: groupId={}, folderId={}, fileId={}, fileName={}",
                    groupId, group.getFolderId(), fileId, fileName);
        } catch (Exception e) {
            // 归档是消息发送的附带动作，失败不能影响聊天：此处兜底并记录，便于后续排查
            log.warn("[GroupFile] 群聊文件归档失败: groupId={}, fileUrl={}, error={}",
                    groupId, fileUrl, e.getMessage(), e);
        }
    }

    /**
     * 查询群文件（分页）。
     * <p>先校验当前用户是群成员，再按建群时绑定的文件夹查询；不做单文件授权过滤。
     * <p>：群没有绑定文件夹时，不再返回空列表，而是直接用群聊记录里的
     * 图片/视频/文件消息充当「群文件」，保证未配置文件夹的群也能看到聊天产生的文件。
     */
    public GroupFilePageDTO listFiles(String groupId, String keyword, int pageNo, int pageSize) {
        assertMember(groupId);
        int safePageNo = Math.max(pageNo, 1);
        int safePageSize = Math.min(Math.max(pageSize, 1), 100);

        ImGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("群不存在"));
        Long folderId = parseFolderId(group.getFolderId());
        if (folderId == null) {
            return listFilesFromMessages(groupId, keyword, safePageNo, safePageSize);
        }

        Map<String, Object> result = fileQueryService.findGroupFolderFiles(
                folderId, keyword == null ? null : keyword.trim(), safePageNo, safePageSize);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> rows = (List<Map<String, Object>>) result.getOrDefault("list", List.of());
        List<GroupFileDTO> files = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            files.add(toFileDTO(row));
        }
        return GroupFilePageDTO.builder()
                .list(files)
                .total(toInt(result.get("total")))
                .pageNo(safePageNo)
                .pageSize(safePageSize)
                .build();
    }

    /**
     * 未绑定群文件夹时，以聊天记录里的附件消息作为群文件。
     * <p>只读、不改数据：翻页与关键字过滤都在 SQL 侧完成，避免全量加载历史消息。
     */
    private GroupFilePageDTO listFilesFromMessages(String groupId, String keyword, int pageNo, int pageSize) {
        String trimmed = isBlank(keyword) ? null
                : keyword.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        long total = messageRepository.countFileMessagesBySessionId(groupId, trimmed);
        if (total <= 0) {
            return GroupFilePageDTO.builder()
                    .list(List.of()).total(0).pageNo(pageNo).pageSize(pageSize).build();
        }
        int offset = (pageNo - 1) * pageSize;
        List<ImMessage> messages = messageRepository.findFileMessagesBySessionIdPage(
                groupId, trimmed, offset, pageSize);
        List<GroupFileDTO> files = new ArrayList<>(messages.size());
        for (ImMessage message : messages) {
            String suffix = resolveSuffix(message.getFileUrl(), message.getFileName());
            files.add(GroupFileDTO.builder()
                    // 未登记到文件管理表，没有文件ID；用消息ID给前端做稳定 key
                    .id(null)
                    .msgId(message.getMsgId())
                    .fileName(resolveMessageFileName(message, suffix))
                    .fileSize(message.getFileSize() == null ? 0L : message.getFileSize())
                    .fileType(resolveFileType(message.getContentType(), suffix))
                    .fileSuffix(suffix)
                    .fileHref(message.getFileUrl())
                    .createBy(message.getFromUserId())
                    .createTime(message.getCreateTime())
                    .build());
        }
        return GroupFilePageDTO.builder()
                .list(files).total((int) Math.min(total, Integer.MAX_VALUE))
                .pageNo(pageNo).pageSize(pageSize).build();
    }

    /**
     * 消息没有原始文件名时（图片/视频常见），退化为 URL 末段文件名，仍没有则按类型+时间生成。
     */
    private String resolveMessageFileName(ImMessage message, String suffix) {
        if (!isBlank(message.getFileName())) {
            return message.getFileName();
        }
        String url = message.getFileUrl();
        int queryIndex = url.indexOf('?');
        String path = queryIndex >= 0 ? url.substring(0, queryIndex) : url;
        int slashIndex = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        String lastSegment = slashIndex >= 0 ? path.substring(slashIndex + 1) : path;
        return lastSegment.indexOf('.') > 0
                ? lastSegment
                : defaultFileName(message.getContentType(), suffix);
    }

    /**
     * 历史群文件回填。
     * <p>把群聊天记录里已存在、但群文件夹中还没有的文件补登记进去；仅群主可触发，重复执行幂等。
     *
     * @return 本次新登记的文件数量
     */
    public int backfill(String groupId) {
        ImGroup group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("群不存在"));
        String currentUserId = String.valueOf(securityUtil.getCurrentUserId());
        if (!group.isOwner(currentUserId)) {
            throw new IllegalArgumentException("只有群主可以回填历史群文件");
        }
        Long folderId = parseFolderId(group.getFolderId());
        if (folderId == null) {
            throw new IllegalArgumentException("该群未绑定群文件夹");
        }

        // 已登记的文件地址，用于去重，保证多次回填不会产生重复群文件
        Set<String> existsHrefs = new HashSet<>(fileQueryService.listFileHrefs(folderId));
        List<ImMessage> messages = messageRepository.findFileMessagesBySessionId(groupId);
        int archived = 0;
        for (ImMessage message : messages) {
            String fileUrl = message.getFileUrl();
            if (isBlank(fileUrl) || existsHrefs.contains(fileUrl)) {
                continue;
            }
            try {
                String senderId = message.getFromUserId() == null ? null : String.valueOf(message.getFromUserId());
                archiveSingle(group, message.getContentType(), message.getFileName(), fileUrl,
                        message.getFileSize(), senderId, message.getFromUsername());
                existsHrefs.add(fileUrl);
                archived++;
            } catch (Exception e) {
                // 单条历史文件失败不影响其它文件，记录后继续
                log.warn("[GroupFile] 历史文件回填失败: groupId={}, fileUrl={}, error={}",
                        groupId, fileUrl, e.getMessage());
            }
        }
        log.info("[GroupFile] 历史群文件回填完成: groupId={}, total={}, archived={}",
                groupId, messages.size(), archived);
        return archived;
    }

    /**
     * 登记单个文件；调用方负责异常兜底。
     */
    private Long archiveSingle(ImGroup group, Integer contentType, String fileName, String fileUrl,
                               Long fileSize, String userId, String userName) {
        Long folderId = parseFolderId(group.getFolderId());
        if (folderId == null) {
            throw new IllegalArgumentException("群文件夹ID非法");
        }
        String suffix = resolveSuffix(fileUrl, fileName);
        FeFileUploadDTO dto = new FeFileUploadDTO();
        dto.setFileName(isBlank(fileName) ? defaultFileName(contentType, suffix) : fileName);
        dto.setFileSize(fileSize == null ? 0L : fileSize);
        dto.setFileType(resolveFileType(contentType, suffix));
        dto.setFileSuffix(suffix);
        dto.setFileParentId(folderId);
        dto.setDescription("群聊「" + group.getGroupName() + "」消息文件");
        // 不做逐成员授权：群文件访问权由 IM 的群成员校验动态控制
        return fileOperationService.saveFile(
                dto, fileUrl, resolvePhysicalPath(fileUrl), userId, userName);
    }

    /** 只读访问群文件也必须是群成员，避免通过 groupId 枚举他人群文件。 */
    private void assertMember(String groupId) {
        String currentUserId = String.valueOf(securityUtil.getCurrentUserId());
        memberRepository.findByGroupIdAndUserId(groupId, currentUserId)
                .orElseThrow(() -> new IllegalArgumentException("您不在该群中，无权查看群文件"));
    }

    /**
     * 把附件 URL 还原为磁盘绝对路径。
     * <p>文件管理模块会校验物理文件是否存在，路径不正确会导致群文件被过滤掉。
     * 非本地上传地址（如外链）返回 null，由文件管理模块按 URL 处理。
     */
    private String resolvePhysicalPath(String fileUrl) {
        if (!fileUrl.startsWith("/")) {
            return null;
        }
        String basePath = FileStorageUtils.getBasePath();
        if (isBlank(basePath)) {
            return null;
        }
        // URL 使用 '/'，落盘使用系统分隔符；basePath 约定以分隔符结尾
        String relative = fileUrl.substring(1).replace("/", File.separator);
        return basePath.endsWith(File.separator) ? basePath + relative : basePath + File.separator + relative;
    }

    /** 解析文件后缀：优先取原始文件名，其次取 URL 末段；统一小写并去掉查询参数。 */
    private String resolveSuffix(String fileUrl, String fileName) {
        String source = !isBlank(fileName) && fileName.contains(".") ? fileName : fileUrl;
        int queryIndex = source.indexOf('?');
        if (queryIndex >= 0) {
            source = source.substring(0, queryIndex);
        }
        int slashIndex = Math.max(source.lastIndexOf('/'), source.lastIndexOf('\\'));
        if (slashIndex >= 0) {
            source = source.substring(slashIndex + 1);
        }
        int dotIndex = source.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == source.length() - 1) {
            return "";
        }
        return source.substring(dotIndex + 1).toLowerCase();
    }

    /** 消息没有原始文件名时（常见于图片/视频），按类型生成可读名称。 */
    private String defaultFileName(Integer contentType, String suffix) {
        String prefix = contentType != null && contentType == 1 ? "图片"
                : contentType != null && contentType == 4 ? "视频" : "群文件";
        String name = prefix + "_" + LocalDateTime.now().format(NAME_TIME_FORMAT);
        return suffix.isEmpty() ? name : name + "." + suffix;
    }

    /** 文件类型口径与文件管理模块上传接口保持一致，保证列表筛选/图标正确。 */
    private String resolveFileType(Integer contentType, String suffix) {
        if (contentType != null && contentType == 1) {
            return "image";
        }
        if (contentType != null && contentType == 4) {
            return "video";
        }
        return switch (suffix) {
            case "jpg", "jpeg", "png", "gif", "bmp", "webp", "svg" -> "image";
            case "mp4", "avi", "mov", "wmv", "flv", "mkv", "webm" -> "video";
            case "mp3", "wav", "flac", "aac", "ogg", "wma" -> "audio";
            case "pdf" -> "pdf";
            case "doc", "docx" -> "word";
            case "xls", "xlsx" -> "excel";
            case "ppt", "pptx" -> "ppt";
            case "txt", "md", "json", "xml", "yaml", "yml" -> "text";
            case "zip", "rar", "7z", "tar", "gz" -> "zip";
            default -> "other";
        };
    }

    /** 群文件夹 ID 在群表里是字符串，文件管理模块用 Long；非法值返回 null。 */
    private Long parseFolderId(String folderId) {
        if (isBlank(folderId)) {
            return null;
        }
        try {
            return Long.valueOf(folderId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 文件管理模块返回的 Map 转展示 DTO。 */
    private GroupFileDTO toFileDTO(Map<String, Object> row) {
        return GroupFileDTO.builder()
                .id(toLong(row.get("id")))
                .fileName(toStringValue(row.get("fileName")))
                .fileSize(toLong(row.get("fileSize")))
                .fileType(toStringValue(row.get("fileType")))
                .fileSuffix(toStringValue(row.get("fileSuffix")))
                .fileHref(toStringValue(row.get("fileHref")))
                .createBy(toStringValue(row.get("createBy")))
                .createTime(toLocalDateTime(row.get("createTime")))
                .build();
    }

    private Long toLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    private Integer toInt(Object value) {
        Long number = toLong(value);
        return number == null ? 0 : number.intValue();
    }

    private String toStringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        if (value instanceof OffsetDateTime offsetDateTime) {
            return offsetDateTime.toLocalDateTime();
        }
        return null;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
