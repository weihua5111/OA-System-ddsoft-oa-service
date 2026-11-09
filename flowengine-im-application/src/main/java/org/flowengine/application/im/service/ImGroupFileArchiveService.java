package org.flowengine.application.im.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.filemanager.application.filemanager.dto.FeFileAuthGrantDTO;
import org.flowengine.filemanager.application.filemanager.dto.FeFileUploadDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileOperationService;
import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.repository.GroupRepository;
import org.springframework.stereotype.Service;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 群聊文件归档服务。
 *
 * <p>20261109-chenweihua：群聊里发送的图片、视频、文件在作为聊天消息落库的同时，
 * 如果该群在建群时绑定了「群文件夹」（{@code im_group.folder_id}），就把同一份物理文件
 * 登记到文件管理模块 {@code fe_file_manager} 的该目录下，使其成为可浏览的「群文件」。
 *
 * <p>设计要点：
 * <ul>
 *   <li>不复制物理文件：消息附件与群文件共用同一份磁盘文件，仅新增文件管理记录，避免双份存储；</li>
 *   <li>可见性：创建者由文件管理模块自动授予全部权限，这里再给群内其他成员补「可读+可下载」，
 *       保证群文件只对群成员可见，不依赖 {@code is_public} 的全员公开语义；</li>
 *   <li>失败隔离：归档异常只告警、不抛出，避免文件管理模块的偶发问题阻断群聊发消息。</li>
 * </ul>
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImGroupFileArchiveService {

    /** 需要归档的消息内容类型：1=图片，2=文件，4=视频，与 ImMessageApplicationServiceImpl 的口径一致 */
    private static final Set<Integer> ARCHIVE_CONTENT_TYPES = Set.of(1, 2, 4);

    /** 无原始文件名时生成的默认名时间戳格式 */
    private static final DateTimeFormatter NAME_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final GroupRepository groupRepository;
    private final FeFileOperationService fileOperationService;

    /**
     * 归档一条群聊消息的附件到群文件夹。
     *
     * @param contentType 消息内容类型（1=图片，2=文件，4=视频）
     * @param groupId     群 ID（群聊消息的接收方 ID）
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
            Long folderId = parseFolderId(group.getFolderId());
            if (folderId == null) {
                // 文件夹 ID 异常时只告警，不影响消息本身
                log.warn("[GroupFile] 群文件夹ID非法，跳过归档: groupId={}, folderId={}", groupId, group.getFolderId());
                return;
            }

            String suffix = resolveSuffix(fileUrl, fileName);
            String displayName = isBlank(fileName) ? defaultFileName(contentType, suffix) : fileName;

            FeFileUploadDTO dto = new FeFileUploadDTO();
            dto.setFileName(displayName);
            dto.setFileSize(fileSize == null ? 0L : fileSize);
            dto.setFileType(resolveFileType(contentType, suffix));
            dto.setFileSuffix(suffix);
            dto.setFileParentId(folderId);
            dto.setDescription("群聊「" + group.getGroupName() + "」消息文件");
            // 群内其他成员补「可读+可下载」权限；发送人由文件管理模块自动授予全部权限
            dto.setAuthGrants(buildMemberGrants(groupId, userId));

            Long fileId = fileOperationService.saveFile(
                    dto, fileUrl, resolvePhysicalPath(fileUrl), userId, userName);
            log.info("[GroupFile] 群聊文件已归档: groupId={}, folderId={}, fileId={}, fileName={}",
                    groupId, folderId, fileId, displayName);
        } catch (Exception e) {
            // 归档是消息发送的附带动作，失败不能影响聊天：此处兜底并记录，便于后续排查
            log.warn("[GroupFile] 群聊文件归档失败: groupId={}, fileUrl={}, error={}",
                    groupId, fileUrl, e.getMessage(), e);
        }
    }

    /**
     * 给群内除发送人以外的成员授予「可读+可下载」权限。
     * <p>不作为公开文件处理，避免群文件被非群成员浏览。
     */
    private List<FeFileAuthGrantDTO> buildMemberGrants(String groupId, String senderUserId) {
        List<ImGroupMember> members = groupRepository.findMembers(groupId);
        List<FeFileAuthGrantDTO> grants = new ArrayList<>(members.size());
        for (ImGroupMember member : members) {
            // 跳过空用户、发送人（发送人已有 owner 权限）、已退群成员
            if (member.getUserId() == null
                    || senderUserId.equals(String.valueOf(member.getUserId()))
                    || "0".equals(member.getIsInGroup())) {
                continue;
            }
            String memberId = String.valueOf(member.getUserId());
            String memberName = isBlank(member.getUserName()) ? memberId : member.getUserName();
            // 参数顺序：授权类型、对象ID、对象名称、可读、可下载、可编辑、可删除、可新建、拥有者
            grants.add(new FeFileAuthGrantDTO("user", memberId, memberName, "1", "1", "0", "0", "0", "0"));
        }
        return grants;
    }

    /**
     * 把附件 URL 还原为磁盘绝对路径。
     * <p>文件管理模块的列表会校验物理文件是否存在，路径不正确会导致群文件被过滤掉。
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

    /**
     * 解析文件后缀：优先取原始文件名，其次取 URL 末段；统一小写并去掉查询参数。
     */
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

    /**
     * 消息没有原始文件名时（常见于图片/视频），按类型生成可读名称。
     */
    private String defaultFileName(Integer contentType, String suffix) {
        String prefix = contentType == 1 ? "图片" : contentType == 4 ? "视频" : "群文件";
        String name = prefix + "_" + LocalDateTime.now().format(NAME_TIME_FORMAT);
        return suffix.isEmpty() ? name : name + "." + suffix;
    }

    /**
     * 文件类型口径与文件管理模块上传接口保持一致，保证列表筛选/图标正确。
     */
    private String resolveFileType(Integer contentType, String suffix) {
        if (contentType == 1) {
            return "image";
        }
        if (contentType == 4) {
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
        try {
            return Long.valueOf(folderId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
