package org.flowengine.workflow.application.portal.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.portal.dto.NoteDTO;
import org.flowengine.workflow.application.portal.dto.NoteLabelDTO;
import org.flowengine.workflow.application.portal.dto.NoteShareDTO;
import org.flowengine.workflow.application.portal.dto.NoteRecordDTO;
import org.flowengine.workflow.application.portal.dto.NoteAppendixDTO;
import org.flowengine.workflow.application.portal.dto.NoteAppendixAddDTO;
import org.flowengine.workflow.domain.model.portal.Note;
import org.flowengine.workflow.domain.model.portal.NoteLabel;
import org.flowengine.workflow.domain.model.portal.NoteShare;
import org.flowengine.workflow.domain.model.portal.NoteRecord;
import org.flowengine.workflow.domain.model.portal.NoteAppendix;
import org.flowengine.workflow.domain.repository.NoteRepository;
import org.flowengine.workflow.domain.repository.NoteLabelRepository;
import org.flowengine.workflow.domain.repository.NoteShareRepository;
import org.flowengine.workflow.domain.repository.NoteRecordRepository;
import org.flowengine.workflow.domain.repository.NoteAppendixRepository;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 笔记应用服务
 * <p>
 * 20261013-A0-2 lane A：R4 整改——本类只依赖 domain 层的领域模型与仓储端口，
 * 不再穿透下层 Mapper/PO。
 */
@Service
@RequiredArgsConstructor
public class NoteApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(NoteApplicationService.class);

    private final NoteRepository noteRepository;
    private final NoteLabelRepository labelRepository;
    private final NoteShareRepository shareRepository;
    private final NoteRecordRepository recordRepository;
    private final NoteAppendixRepository appendixRepository;

    private static final int DEFAULT_PAGE_SIZE = 20;

    /**
     * 校验会话用户是指定笔记的属主，否则拒绝（F-07 纵深防御）
     */
    private void requireNoteOwner(Long noteId) {
        Note note = noteRepository.findByIdAndUserId(noteId, LoginHelper.getUserIdStr()).orElse(null);
        if (note == null) {
            throw new IllegalArgumentException("笔记不存在或无权访问: " + noteId);
        }
    }

    // -------------------- 笔记 CRUD --------------------

    /**
     * 获取用户笔记列表
     */
    public List<NoteDTO> getNotes(String userId, int page, int pageSize) {
        log.info("获取笔记列表: userId={}, page={}, pageSize={}", userId, page, pageSize);
        int offset = (page - 1) * pageSize;
        int limit = pageSize > 0 ? pageSize : DEFAULT_PAGE_SIZE;
        return noteRepository.findByUserIdPaginated(userId, limit, offset).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取置顶笔记
     */
    public List<NoteDTO> getTopNotes(String userId) {
        log.info("获取置顶笔记: userId={}", userId);
        return noteRepository.findTopNotesByUserId(userId).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取星标笔记
     */
    public List<NoteDTO> getStarNotes(String userId) {
        log.info("获取星标笔记: userId={}", userId);
        return noteRepository.findStarNotesByUserId(userId).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取笔记详情
     */
    public NoteDTO getNoteById(Long id, String userId) {
        log.info("获取笔记详情: id={}, userId={}", id, userId);
        Note note = noteRepository.findByIdAndUserId(id, userId).orElse(null);
        if (note == null) {
            return null;
        }
        NoteDTO dto = toDTO(note);
        // 增量阅读数
        noteRepository.incrementViewCount(id);
        return dto;
    }

    /**
     * 搜索笔记
     */
    public List<NoteDTO> searchNotes(String userId, String keyword) {
        log.info("搜索笔记: userId={}, keyword={}", userId, keyword);
        String pattern = "%" + keyword + "%";
        return noteRepository.searchByKeyword(userId, pattern, 50).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 创建笔记
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createNote(NoteDTO dto, String operator) {
        log.info("创建笔记: title={}, operator={}", dto.getTitle(), operator);
        Note note = toDomain(dto);
        note.setDelFlag(0);
        note.setStatus(dto.getStatus() != null ? dto.getStatus() : 0);
        note.setCreateBy(operator);
        note.setCreateTime(LocalDateTime.now());
        note.setUpdateBy(operator);
        note.setUpdateTime(LocalDateTime.now());
        note.setLikeCount(0);
        note.setCommentCount(0);
        note.setViewCount(0);
        Note saved = noteRepository.insert(note);

        // 记录操作日志
        recordOperation(saved.getId(), "create", "创建笔记", operator, null);
        return saved.getId();
    }

    /**
     * 更新笔记
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateNote(Long id, NoteDTO dto, String operator) {
        log.info("更新笔记: id={}, operator={}", id, operator);
        // 20261017-安全整改：归属校验一律使用会话用户，忽略 DTO 中的 userId（F-07）
        String currentUserId = LoginHelper.getUserIdStr();
        Note note = noteRepository.findByIdAndUserId(id, currentUserId).orElse(null);
        if (note == null) {
            throw new IllegalArgumentException("笔记不存在或无权修改: " + id);
        }
        note.setTitle(dto.getTitle());
        note.setContent(dto.getContent());
        note.setSummary(dto.getSummary());
        note.setNoteType(dto.getNoteType() != null ? dto.getNoteType() : 0);
        note.setCategory(dto.getCategory() != null ? dto.getCategory() : "personal");
        note.setProjectId(dto.getProjectId());
        if (dto.getLabelIds() != null && !dto.getLabelIds().isEmpty()) {
            note.setLabelIds(dto.getLabelIds().stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        note.setColorTag(dto.getColorTag());
        note.setIsTop(dto.getIsTop() != null ? dto.getIsTop() : 0);
        note.setIsStar(dto.getIsStar() != null ? dto.getIsStar() : 0);
        note.setVisibility(dto.getVisibility() != null ? dto.getVisibility() : "private");
        note.setUpdateBy(operator);
        note.setUpdateTime(LocalDateTime.now());
        noteRepository.updateById(note);

        // 记录操作日志
        recordOperation(id, "update", "更新笔记内容", operator, null);
    }

    /**
     * 删除笔记（逻辑删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteNote(Long id, String userId, String operator) {
        log.info("删除笔记: id={}, userId={}, operator={}", id, userId, operator);
        int affected = noteRepository.softDelete(id, userId, operator);
        if (affected == 0) {
            throw new IllegalArgumentException("笔记不存在或无权删除: " + id);
        }
        recordOperation(id, "delete", "删除笔记", operator, null);
    }

    /**
     * 永久删除笔记
     */
    @Transactional(rollbackFor = Exception.class)
    public void permanentDeleteNote(Long id, String userId) {
        log.info("永久删除笔记: id={}, userId={}", id, userId);
        noteRepository.permanentDelete(id, userId);
    }

    /**
     * 恢复已删除笔记
     */
    @Transactional(rollbackFor = Exception.class)
    public void restoreNote(Long id, String userId, String operator) {
        log.info("恢复笔记: id={}, userId={}, operator={}", id, userId, operator);
        noteRepository.restore(id, userId, operator);
        recordOperation(id, "restore", "恢复已删除笔记", operator, null);
    }

    /**
     * 切换置顶状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleTop(Long id, String userId, String operator) {
        log.info("切换置顶状态: id={}, userId={}", id, userId);
        Note note = noteRepository.findByIdAndUserId(id, userId).orElse(null);
        if (note == null) {
            throw new IllegalArgumentException("笔记不存在: " + id);
        }
        note.setIsTop(note.getIsTop() == 1 ? 0 : 1);
        note.setUpdateBy(operator);
        note.setUpdateTime(LocalDateTime.now());
        noteRepository.updateById(note);
    }

    /**
     * 切换星标状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleStar(Long id, String userId, String operator) {
        log.info("切换星标状态: id={}, userId={}", id, userId);
        Note note = noteRepository.findByIdAndUserId(id, userId).orElse(null);
        if (note == null) {
            throw new IllegalArgumentException("笔记不存在: " + id);
        }
        note.setIsStar(note.getIsStar() == 1 ? 0 : 1);
        note.setUpdateBy(operator);
        note.setUpdateTime(LocalDateTime.now());
        noteRepository.updateById(note);
    }

    // -------------------- 标签管理 --------------------

    /**
     * 获取用户标签列表
     */
    public List<NoteLabelDTO> getLabels(String userId) {
        log.info("获取标签列表: userId={}", userId);
        return labelRepository.findByUserId(userId).stream()
            .map(this::toLabelDTO)
            .collect(Collectors.toList());
    }

    /**
     * 创建标签
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createLabel(NoteLabelDTO dto, String userId) {
        log.info("创建标签: name={}, userId={}", dto.getName(), userId);
        if (labelRepository.countByUserIdAndName(userId, dto.getName()) > 0) {
            throw new IllegalArgumentException("标签名称已存在: " + dto.getName());
        }
        NoteLabel label = new NoteLabel();
        label.setName(dto.getName());
        label.setColor(dto.getColor() != null ? dto.getColor() : "#1890ff");
        label.setIcon(dto.getIcon());
        label.setUserId(userId);
        label.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        label.setUseCount(0);
        label.setCreateTime(LocalDateTime.now());
        label.setUpdateTime(LocalDateTime.now());
        NoteLabel saved = labelRepository.insert(label);
        return saved.getId();
    }

    /**
     * 删除标签
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteLabel(Long id, String userId) {
        log.info("删除标签: id={}, userId={}", id, userId);
        int deleted = labelRepository.deleteByIdAndUserId(id, userId);
        if (deleted == 0) {
            throw new IllegalArgumentException("标签不存在或无权删除: " + id);
        }
    }

    // -------------------- 分享管理 --------------------

    /**
     * 获取笔记分享列表
     */
    public List<NoteShareDTO> getShares(Long noteId) {
        log.info("获取笔记分享: noteId={}", noteId);
        requireNoteOwner(noteId);
        return shareRepository.findByNoteId(noteId).stream()
            .map(this::toShareDTO)
            .collect(Collectors.toList());
    }

    /**
     * 创建分享
     */
    @Transactional(rollbackFor = Exception.class)
    public String createShare(Long noteId, NoteShareDTO dto, String operator) {
        log.info("创建分享: noteId={}, operator={}", noteId, operator);
        requireNoteOwner(noteId);
        String shareCode = generateShareCode();
        NoteShare share = new NoteShare();
        share.setNoteId(noteId);
        share.setShareCode(shareCode);
        share.setShareTitle(dto.getShareTitle());
        share.setShareType(dto.getShareType() != null ? dto.getShareType() : "link");
        share.setShareScope(dto.getShareScope() != null ? dto.getShareScope() : "public");
        share.setAccessPassword(dto.getAccessPassword());
        share.setExpireType(dto.getExpireType() != null ? dto.getExpireType() : "forever");
        share.setExpireValue(dto.getExpireValue());
        share.setMaxAccessTimes(dto.getMaxAccessTimes());
        share.setAccessTimes(0);
        share.setShareBy(operator);
        share.setShareTo(dto.getShareTo());
        share.setEnabled(1);
        share.setCreateTime(LocalDateTime.now());

        // 计算过期时间
        if ("days".equals(dto.getExpireType()) && dto.getExpireValue() != null) {
            share.setExpireTime(LocalDateTime.now().plusDays(dto.getExpireValue()));
        } else if ("times".equals(dto.getExpireType())) {
            share.setExpireTime(null);
        } else {
            share.setExpireTime(null);
        }

        shareRepository.insert(share);
        recordOperation(noteId, "share", "创建分享链接: " + shareCode, operator, null);
        return shareCode;
    }

    /**
     * 根据分享码获取分享信息
     */
    public NoteShareDTO getShareByCode(String shareCode) {
        log.info("获取分享: shareCode={}", shareCode);
        NoteShare share = shareRepository.findByShareCode(shareCode).orElse(null);
        if (share == null) {
            return null;
        }
        // 检查是否过期
        if (share.getExpireTime() != null && share.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("分享链接已过期");
        }
        // 检查访问次数
        if (share.getMaxAccessTimes() != null && share.getAccessTimes() >= share.getMaxAccessTimes()) {
            throw new IllegalStateException("分享链接访问次数已用尽");
        }
        // 增量访问次数
        shareRepository.incrementAccessTimes(share.getId());
        return toShareDTO(share);
    }

    /**
     * 禁用分享
     */
    @Transactional(rollbackFor = Exception.class)
    public void disableShare(Long id) {
        log.info("禁用分享: id={}", id);
        NoteShare share = shareRepository.findById(id).orElseThrow(
            () -> new IllegalArgumentException("分享不存在: " + id));
        requireNoteOwner(share.getNoteId());
        shareRepository.disable(id);
    }

    // -------------------- 操作记录 --------------------

    /**
     * 获取笔记操作记录
     */
    public List<NoteRecordDTO> getNoteRecords(Long noteId, int limit) {
        log.info("获取笔记操作记录: noteId={}, limit={}", noteId, limit);
        requireNoteOwner(noteId);
        int fetchLimit = (limit > 0 && limit <= 100) ? limit : 50;
        return recordRepository.findByNoteId(noteId, fetchLimit).stream()
            .map(this::toRecordDTO)
            .collect(Collectors.toList());
    }

    // -------------------- 附件管理 --------------------

    /**
     * 获取笔记附件列表
     */
    public List<NoteAppendixDTO> getAppendixList(Long noteId) {
        log.info("获取笔记附件列表: noteId={}", noteId);
        requireNoteOwner(noteId);
        return appendixRepository.findByNoteId(noteId).stream()
            .map(this::toAppendixDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取单个附件详情
     */
    public NoteAppendixDTO getAppendixById(Long noteId, Long appendixId) {
        log.info("获取附件详情: noteId={}, appendixId={}", noteId, appendixId);
        requireNoteOwner(noteId);
        NoteAppendix appendix = appendixRepository.findByIdAndNoteId(appendixId, noteId).orElse(null);
        if (appendix == null) {
            return null;
        }
        return toAppendixDTO(appendix);
    }

    /**
     * 添加附件到笔记
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addAppendix(Long noteId, NoteAppendixAddDTO dto, String operator) {
        log.info("添加笔记附件: noteId={}, fileId={}, operator={}", noteId, dto.getFileId(), operator);

        // 检查笔记是否存在且属于当前用户（20261017-安全整改：不再回落到 findById 任意归属）
        requireNoteOwner(noteId);

        // 检查附件是否已存在
        if (appendixRepository.existsByNoteIdAndFileId(noteId, dto.getFileId())) {
            throw new IllegalStateException("该文件已关联到此笔记");
        }

        NoteAppendix appendix = new NoteAppendix();
        appendix.setNoteId(noteId);
        appendix.setFileId(dto.getFileId());
        appendix.setFileName(dto.getFileName());
        appendix.setFileSize(dto.getFileSize());
        appendix.setFileType(dto.getFileType());
        appendix.setFileUrl(dto.getFileUrl());
        appendix.setFileExt(dto.getFileExt());
        appendix.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        appendix.setRemark(dto.getRemark());
        appendix.setCreateBy(operator);
        appendix.setCreateTime(LocalDateTime.now());
        appendix.setUpdateBy(operator);
        appendix.setUpdateTime(LocalDateTime.now());

        NoteAppendix saved = appendixRepository.insert(appendix);
        recordOperation(noteId, "appendix_add", "添加附件: " + dto.getFileName(), operator, null);
        return saved.getId();
    }

    /**
     * 删除笔记附件
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAppendix(Long noteId, Long appendixId, String operator) {
        log.info("删除笔记附件: noteId={}, appendixId={}, operator={}", noteId, appendixId, operator);
        requireNoteOwner(noteId);
        int deleted = appendixRepository.deleteByIdAndNoteId(appendixId, noteId);
        if (deleted == 0) {
            throw new IllegalArgumentException("附件不存在或无权删除");
        }
        recordOperation(noteId, "appendix_delete", "删除附件ID: " + appendixId, operator, null);
    }

    /**
     * 批量删除笔记附件
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAppendixBatch(Long noteId, List<Long> appendixIds, String operator) {
        log.info("批量删除笔记附件: noteId={}, count={}, operator={}", noteId, appendixIds.size(), operator);
        requireNoteOwner(noteId);
        for (Long appendixId : appendixIds) {
            appendixRepository.deleteByIdAndNoteId(appendixId, noteId);
        }
        recordOperation(noteId, "appendix_delete_batch", "批量删除附件: " + appendixIds.size() + "个", operator, null);
    }

    /**
     * 更新附件排序
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateAppendixSortOrder(Long noteId, Long appendixId, Integer sortOrder, String operator) {
        log.info("更新附件排序: noteId={}, appendixId={}, sortOrder={}", noteId, appendixId, sortOrder);
        requireNoteOwner(noteId);
        appendixRepository.updateSortOrder(appendixId, sortOrder, operator);
    }

    // -------------------- 私有方法 --------------------

    /**
     * 记录操作日志
     */
    private void recordOperation(Long noteId, String operateType, String operateDesc, String operator, String detail) {
        try {
            NoteRecord record = new NoteRecord();
            record.setNoteId(noteId);
            record.setOperateType(operateType);
            record.setOperateDesc(operateDesc);
            record.setOperateDetail(detail);
            record.setOperateBy(operator);
            record.setOperateName(operator);
            record.setOperateIp("127.0.0.1");
            record.setCreateTime(LocalDateTime.now());
            recordRepository.insert(record);
        } catch (Exception e) {
            log.warn("记录操作日志失败: {}", e.getMessage());
        }
    }

    /**
     * 生成分享码
     */
    private String generateShareCode() {
        return java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    /**
     * 领域模型 -> DTO 转换
     */
    private NoteDTO toDTO(Note note) {
        List<Long> labelIdList = null;
        if (note.getLabelIds() != null && !note.getLabelIds().isBlank()) {
            labelIdList = Arrays.stream(note.getLabelIds().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::parseLong)
                .collect(Collectors.toList());
        }
        return NoteDTO.builder()
            .id(note.getId())
            .title(note.getTitle())
            .content(note.getContent())
            .summary(note.getSummary())
            .noteType(note.getNoteType())
            .category(note.getCategory())
            .projectId(note.getProjectId())
            .labelIds(labelIdList)
            .colorTag(note.getColorTag())
            .isTop(note.getIsTop())
            .isStar(note.getIsStar())
            .visibility(note.getVisibility())
            .likeCount(note.getLikeCount())
            .commentCount(note.getCommentCount())
            .viewCount(note.getViewCount())
            .status(note.getStatus())
            .userId(note.getUserId())
            .createBy(note.getCreateBy())
            .createTime(note.getCreateTime())
            .updateBy(note.getUpdateBy())
            .updateTime(note.getUpdateTime())
            .labels(null)
            .build();
    }

    /**
     * DTO -> 领域模型 转换
     */
    private Note toDomain(NoteDTO dto) {
        Note note = new Note();
        note.setId(dto.getId());
        note.setTitle(dto.getTitle());
        note.setContent(dto.getContent());
        note.setSummary(dto.getSummary());
        note.setNoteType(dto.getNoteType() != null ? dto.getNoteType() : 0);
        note.setCategory(dto.getCategory() != null ? dto.getCategory() : "personal");
        note.setProjectId(dto.getProjectId());
        if (dto.getLabelIds() != null && !dto.getLabelIds().isEmpty()) {
            note.setLabelIds(dto.getLabelIds().stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        note.setColorTag(dto.getColorTag());
        note.setIsTop(dto.getIsTop() != null ? dto.getIsTop() : 0);
        note.setIsStar(dto.getIsStar() != null ? dto.getIsStar() : 0);
        note.setVisibility(dto.getVisibility() != null ? dto.getVisibility() : "private");
        note.setUserId(dto.getUserId());
        return note;
    }

    private NoteLabelDTO toLabelDTO(NoteLabel label) {
        return NoteLabelDTO.builder()
            .id(label.getId())
            .name(label.getName())
            .color(label.getColor())
            .icon(label.getIcon())
            .userId(label.getUserId())
            .sortOrder(label.getSortOrder())
            .useCount(label.getUseCount())
            .createTime(label.getCreateTime())
            .updateTime(label.getUpdateTime())
            .build();
    }

    private NoteShareDTO toShareDTO(NoteShare share) {
        return NoteShareDTO.builder()
            .id(share.getId())
            .noteId(share.getNoteId())
            .shareCode(share.getShareCode())
            .shareTitle(share.getShareTitle())
            .shareType(share.getShareType())
            .shareScope(share.getShareScope())
            .accessPassword(null)
            .expireType(share.getExpireType())
            .expireValue(share.getExpireValue())
            .maxAccessTimes(share.getMaxAccessTimes())
            .accessTimes(share.getAccessTimes())
            .shareBy(share.getShareBy())
            .shareTo(share.getShareTo())
            .enabled(share.getEnabled())
            .expireTime(share.getExpireTime())
            .createTime(share.getCreateTime())
            .build();
    }

    private NoteRecordDTO toRecordDTO(NoteRecord record) {
        return NoteRecordDTO.builder()
            .id(record.getId())
            .noteId(record.getNoteId())
            .operateType(record.getOperateType())
            .operateDesc(record.getOperateDesc())
            .operateDetail(record.getOperateDetail())
            .operateBy(record.getOperateBy())
            .operateName(record.getOperateName())
            .operateIp(record.getOperateIp())
            .createTime(record.getCreateTime())
            .build();
    }

    private NoteAppendixDTO toAppendixDTO(NoteAppendix appendix) {
        return NoteAppendixDTO.builder()
            .id(appendix.getId())
            .noteId(appendix.getNoteId())
            .fileId(appendix.getFileId())
            .fileName(appendix.getFileName())
            .fileSize(appendix.getFileSize())
            .fileType(appendix.getFileType())
            .fileUrl(appendix.getFileUrl())
            .fileExt(appendix.getFileExt())
            .sortOrder(appendix.getSortOrder())
            .remark(appendix.getRemark())
            .createBy(appendix.getCreateBy())
            .createTime(appendix.getCreateTime())
            .updateBy(appendix.getUpdateBy())
            .updateTime(appendix.getUpdateTime())
            .build();
    }
}
