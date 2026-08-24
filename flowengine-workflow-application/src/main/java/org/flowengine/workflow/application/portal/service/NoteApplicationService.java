package org.flowengine.workflow.application.portal.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.portal.dto.NoteDTO;
import org.flowengine.workflow.application.portal.dto.NoteLabelDTO;
import org.flowengine.workflow.application.portal.dto.NoteShareDTO;
import org.flowengine.workflow.application.portal.dto.NoteRecordDTO;
import org.flowengine.workflow.application.portal.dto.NoteAppendixDTO;
import org.flowengine.workflow.application.portal.dto.NoteAppendixAddDTO;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteMapper;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteLabelMapper;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteShareMapper;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteRecordMapper;
import org.flowengine.workflow.infrastructure.portal.mapper.NoteAppendixMapper;
import org.flowengine.workflow.infrastructure.portal.persistence.NotePO;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteLabelPO;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteSharePO;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteRecordPO;
import org.flowengine.workflow.infrastructure.portal.persistence.NoteAppendixPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 笔记应用服务
 */
@Service
@RequiredArgsConstructor
public class NoteApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(NoteApplicationService.class);

    private final NoteMapper noteMapper;
    private final NoteLabelMapper labelMapper;
    private final NoteShareMapper shareMapper;
    private final NoteRecordMapper recordMapper;
    private final NoteAppendixMapper appendixMapper;

    private static final int DEFAULT_PAGE_SIZE = 20;

    // -------------------- 笔记 CRUD --------------------

    /**
     * 获取用户笔记列表
     */
    public List<NoteDTO> getNotes(String userId, int page, int pageSize) {
        log.info("获取笔记列表: userId={}, page={}, pageSize={}", userId, page, pageSize);
        int offset = (page - 1) * pageSize;
        int limit = pageSize > 0 ? pageSize : DEFAULT_PAGE_SIZE;
        return noteMapper.selectByUserIdPaginated(userId, limit, offset).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取置顶笔记
     */
    public List<NoteDTO> getTopNotes(String userId) {
        log.info("获取置顶笔记: userId={}", userId);
        return noteMapper.selectTopNotesByUserId(userId).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取星标笔记
     */
    public List<NoteDTO> getStarNotes(String userId) {
        log.info("获取星标笔记: userId={}", userId);
        return noteMapper.selectStarNotesByUserId(userId).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取笔记详情
     */
    public NoteDTO getNoteById(Long id, String userId) {
        log.info("获取笔记详情: id={}, userId={}", id, userId);
        NotePO po = noteMapper.selectByIdAndUserId(id, userId);
        if (po == null) {
            return null;
        }
        NoteDTO dto = toDTO(po);
        // 增量阅读数
        noteMapper.incrementViewCount(id);
        return dto;
    }

    /**
     * 搜索笔记
     */
    public List<NoteDTO> searchNotes(String userId, String keyword) {
        log.info("搜索笔记: userId={}, keyword={}", userId, keyword);
        String pattern = "%" + keyword + "%";
        return noteMapper.searchByKeyword(userId, pattern, 50).stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
    }

    /**
     * 创建笔记
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createNote(NoteDTO dto, String operator) {
        log.info("创建笔记: title={}, operator={}", dto.getTitle(), operator);
        NotePO po = toPO(dto);
        po.setDelFlag(0);
        po.setStatus(dto.getStatus() != null ? dto.getStatus() : 0);
        po.setCreateBy(operator);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
        po.setLikeCount(0);
        po.setCommentCount(0);
        po.setViewCount(0);
        noteMapper.insert(po);

        // 记录操作日志
        recordOperation(po.getId(), "create", "创建笔记", operator, null);
        return po.getId();
    }

    /**
     * 更新笔记
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateNote(Long id, NoteDTO dto, String operator) {
        log.info("更新笔记: id={}, operator={}", id, operator);
        NotePO po = noteMapper.selectByIdAndUserId(id, dto.getUserId());
        if (po == null) {
            throw new IllegalArgumentException("笔记不存在或无权修改: " + id);
        }
        po.setTitle(dto.getTitle());
        po.setContent(dto.getContent());
        po.setSummary(dto.getSummary());
        po.setNoteType(dto.getNoteType() != null ? dto.getNoteType() : 0);
        po.setCategory(dto.getCategory() != null ? dto.getCategory() : "personal");
        po.setProjectId(dto.getProjectId());
        if (dto.getLabelIds() != null && !dto.getLabelIds().isEmpty()) {
            po.setLabelIds(dto.getLabelIds().stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        po.setColorTag(dto.getColorTag());
        po.setIsTop(dto.getIsTop() != null ? dto.getIsTop() : 0);
        po.setIsStar(dto.getIsStar() != null ? dto.getIsStar() : 0);
        po.setVisibility(dto.getVisibility() != null ? dto.getVisibility() : "private");
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
        noteMapper.updateById(po);

        // 记录操作日志
        recordOperation(id, "update", "更新笔记内容", operator, null);
    }

    /**
     * 删除笔记（逻辑删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteNote(Long id, String userId, String operator) {
        log.info("删除笔记: id={}, userId={}, operator={}", id, userId, operator);
        int affected = noteMapper.softDelete(id, userId, operator);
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
        noteMapper.permanentDelete(id, userId);
    }

    /**
     * 恢复已删除笔记
     */
    @Transactional(rollbackFor = Exception.class)
    public void restoreNote(Long id, String userId, String operator) {
        log.info("恢复笔记: id={}, userId={}, operator={}", id, userId, operator);
        noteMapper.restore(id, userId, operator);
        recordOperation(id, "restore", "恢复已删除笔记", operator, null);
    }

    /**
     * 切换置顶状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleTop(Long id, String userId, String operator) {
        log.info("切换置顶状态: id={}, userId={}", id, userId);
        NotePO po = noteMapper.selectByIdAndUserId(id, userId);
        if (po == null) {
            throw new IllegalArgumentException("笔记不存在: " + id);
        }
        po.setIsTop(po.getIsTop() == 1 ? 0 : 1);
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
        noteMapper.updateById(po);
    }

    /**
     * 切换星标状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void toggleStar(Long id, String userId, String operator) {
        log.info("切换星标状态: id={}, userId={}", id, userId);
        NotePO po = noteMapper.selectByIdAndUserId(id, userId);
        if (po == null) {
            throw new IllegalArgumentException("笔记不存在: " + id);
        }
        po.setIsStar(po.getIsStar() == 1 ? 0 : 1);
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
        noteMapper.updateById(po);
    }

    // -------------------- 标签管理 --------------------

    /**
     * 获取用户标签列表
     */
    public List<NoteLabelDTO> getLabels(String userId) {
        log.info("获取标签列表: userId={}", userId);
        return labelMapper.selectByUserId(userId).stream()
            .map(this::toLabelDTO)
            .collect(Collectors.toList());
    }

    /**
     * 创建标签
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createLabel(NoteLabelDTO dto, String userId) {
        log.info("创建标签: name={}, userId={}", dto.getName(), userId);
        if (labelMapper.countByUserIdAndName(userId, dto.getName()) > 0) {
            throw new IllegalArgumentException("标签名称已存在: " + dto.getName());
        }
        NoteLabelPO po = new NoteLabelPO();
        po.setName(dto.getName());
        po.setColor(dto.getColor() != null ? dto.getColor() : "#1890ff");
        po.setIcon(dto.getIcon());
        po.setUserId(userId);
        po.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        po.setUseCount(0);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        labelMapper.insert(po);
        return po.getId();
    }

    /**
     * 删除标签
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteLabel(Long id, String userId) {
        log.info("删除标签: id={}, userId={}", id, userId);
        int deleted = labelMapper.deleteByIdAndUserId(id, userId);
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
        return shareMapper.selectByNoteId(noteId).stream()
            .map(this::toShareDTO)
            .collect(Collectors.toList());
    }

    /**
     * 创建分享
     */
    @Transactional(rollbackFor = Exception.class)
    public String createShare(Long noteId, NoteShareDTO dto, String operator) {
        log.info("创建分享: noteId={}, operator={}", noteId, operator);
        String shareCode = generateShareCode();
        NoteSharePO po = new NoteSharePO();
        po.setNoteId(noteId);
        po.setShareCode(shareCode);
        po.setShareTitle(dto.getShareTitle());
        po.setShareType(dto.getShareType() != null ? dto.getShareType() : "link");
        po.setShareScope(dto.getShareScope() != null ? dto.getShareScope() : "public");
        po.setAccessPassword(dto.getAccessPassword());
        po.setExpireType(dto.getExpireType() != null ? dto.getExpireType() : "forever");
        po.setExpireValue(dto.getExpireValue());
        po.setMaxAccessTimes(dto.getMaxAccessTimes());
        po.setAccessTimes(0);
        po.setShareBy(operator);
        po.setShareTo(dto.getShareTo());
        po.setEnabled(1);
        po.setCreateTime(LocalDateTime.now());

        // 计算过期时间
        if ("days".equals(dto.getExpireType()) && dto.getExpireValue() != null) {
            po.setExpireTime(LocalDateTime.now().plusDays(dto.getExpireValue()));
        } else if ("times".equals(dto.getExpireType())) {
            po.setExpireTime(null);
        } else {
            po.setExpireTime(null);
        }

        shareMapper.insert(po);
        recordOperation(noteId, "share", "创建分享链接: " + shareCode, operator, null);
        return shareCode;
    }

    /**
     * 根据分享码获取分享信息
     */
    public NoteShareDTO getShareByCode(String shareCode) {
        log.info("获取分享: shareCode={}", shareCode);
        NoteSharePO po = shareMapper.selectByShareCode(shareCode);
        if (po == null) {
            return null;
        }
        // 检查是否过期
        if (po.getExpireTime() != null && po.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new IllegalStateException("分享链接已过期");
        }
        // 检查访问次数
        if (po.getMaxAccessTimes() != null && po.getAccessTimes() >= po.getMaxAccessTimes()) {
            throw new IllegalStateException("分享链接访问次数已用尽");
        }
        // 增量访问次数
        shareMapper.incrementAccessTimes(po.getId());
        return toShareDTO(po);
    }

    /**
     * 禁用分享
     */
    @Transactional(rollbackFor = Exception.class)
    public void disableShare(Long id) {
        log.info("禁用分享: id={}", id);
        shareMapper.disable(id);
    }

    // -------------------- 操作记录 --------------------

    /**
     * 获取笔记操作记录
     */
    public List<NoteRecordDTO> getNoteRecords(Long noteId, int limit) {
        log.info("获取笔记操作记录: noteId={}, limit={}", noteId, limit);
        int fetchLimit = (limit > 0 && limit <= 100) ? limit : 50;
        return recordMapper.selectByNoteId(noteId, fetchLimit).stream()
            .map(this::toRecordDTO)
            .collect(Collectors.toList());
    }

    // -------------------- 附件管理 --------------------

    /**
     * 获取笔记附件列表
     */
    public List<NoteAppendixDTO> getAppendixList(Long noteId) {
        log.info("获取笔记附件列表: noteId={}", noteId);
        return appendixMapper.selectByNoteId(noteId).stream()
            .map(this::toAppendixDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取单个附件详情
     */
    public NoteAppendixDTO getAppendixById(Long noteId, Long appendixId) {
        log.info("获取附件详情: noteId={}, appendixId={}", noteId, appendixId);
        NoteAppendixPO po = appendixMapper.selectByIdAndNoteId(appendixId, noteId);
        if (po == null) {
            return null;
        }
        return toAppendixDTO(po);
    }

    /**
     * 添加附件到笔记
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addAppendix(Long noteId, NoteAppendixAddDTO dto, String operator) {
        log.info("添加笔记附件: noteId={}, fileId={}, operator={}", noteId, dto.getFileId(), operator);
        
        // 检查笔记是否存在
        NotePO note = noteMapper.selectByIdAndUserId(noteId, operator);
        if (note == null) {
            // 笔记可能以其他方式存在，尝试直接检查
            note = noteMapper.selectById(noteId);
            if (note == null) {
                throw new IllegalArgumentException("笔记不存在: " + noteId);
            }
        }

        // 检查附件是否已存在
        if (appendixMapper.existsByNoteIdAndFileId(noteId, dto.getFileId()) > 0) {
            throw new IllegalStateException("该文件已关联到此笔记");
        }

        NoteAppendixPO po = new NoteAppendixPO();
        po.setNoteId(noteId);
        po.setFileId(dto.getFileId());
        po.setFileName(dto.getFileName());
        po.setFileSize(dto.getFileSize());
        po.setFileType(dto.getFileType());
        po.setFileUrl(dto.getFileUrl());
        po.setFileExt(dto.getFileExt());
        po.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        po.setRemark(dto.getRemark());
        po.setCreateBy(operator);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(operator);
        po.setUpdateTime(LocalDateTime.now());
        
        appendixMapper.insert(po);
        recordOperation(noteId, "appendix_add", "添加附件: " + dto.getFileName(), operator, null);
        return po.getId();
    }

    /**
     * 删除笔记附件
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAppendix(Long noteId, Long appendixId, String operator) {
        log.info("删除笔记附件: noteId={}, appendixId={}, operator={}", noteId, appendixId, operator);
        int deleted = appendixMapper.deleteByIdAndNoteId(appendixId, noteId);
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
        for (Long appendixId : appendixIds) {
            appendixMapper.deleteByIdAndNoteId(appendixId, noteId);
        }
        recordOperation(noteId, "appendix_delete_batch", "批量删除附件: " + appendixIds.size() + "个", operator, null);
    }

    /**
     * 更新附件排序
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateAppendixSortOrder(Long noteId, Long appendixId, Integer sortOrder, String operator) {
        log.info("更新附件排序: noteId={}, appendixId={}, sortOrder={}", noteId, appendixId, sortOrder);
        appendixMapper.updateSortOrder(appendixId, sortOrder, operator);
    }

    // -------------------- 私有方法 --------------------

    /**
     * 记录操作日志
     */
    private void recordOperation(Long noteId, String operateType, String operateDesc, String operator, String detail) {
        try {
            NoteRecordPO po = new NoteRecordPO();
            po.setNoteId(noteId);
            po.setOperateType(operateType);
            po.setOperateDesc(operateDesc);
            po.setOperateDetail(detail);
            po.setOperateBy(operator);
            po.setOperateName(operator);
            po.setOperateIp("127.0.0.1");
            po.setCreateTime(LocalDateTime.now());
            recordMapper.insert(po);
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
     * PO -> DTO 转换
     */
    private NoteDTO toDTO(NotePO po) {
        List<Long> labelIdList = null;
        if (po.getLabelIds() != null && !po.getLabelIds().isBlank()) {
            labelIdList = Arrays.stream(po.getLabelIds().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::parseLong)
                .collect(Collectors.toList());
        }
        return NoteDTO.builder()
            .id(po.getId())
            .title(po.getTitle())
            .content(po.getContent())
            .summary(po.getSummary())
            .noteType(po.getNoteType())
            .category(po.getCategory())
            .projectId(po.getProjectId())
            .labelIds(labelIdList)
            .colorTag(po.getColorTag())
            .isTop(po.getIsTop())
            .isStar(po.getIsStar())
            .visibility(po.getVisibility())
            .likeCount(po.getLikeCount())
            .commentCount(po.getCommentCount())
            .viewCount(po.getViewCount())
            .status(po.getStatus())
            .userId(po.getUserId())
            .createBy(po.getCreateBy())
            .createTime(po.getCreateTime())
            .updateBy(po.getUpdateBy())
            .updateTime(po.getUpdateTime())
            .labels(null)
            .build();
    }

    /**
     * DTO -> PO 转换
     */
    private NotePO toPO(NoteDTO dto) {
        NotePO po = new NotePO();
        po.setId(dto.getId());
        po.setTitle(dto.getTitle());
        po.setContent(dto.getContent());
        po.setSummary(dto.getSummary());
        po.setNoteType(dto.getNoteType() != null ? dto.getNoteType() : 0);
        po.setCategory(dto.getCategory() != null ? dto.getCategory() : "personal");
        po.setProjectId(dto.getProjectId());
        if (dto.getLabelIds() != null && !dto.getLabelIds().isEmpty()) {
            po.setLabelIds(dto.getLabelIds().stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        po.setColorTag(dto.getColorTag());
        po.setIsTop(dto.getIsTop() != null ? dto.getIsTop() : 0);
        po.setIsStar(dto.getIsStar() != null ? dto.getIsStar() : 0);
        po.setVisibility(dto.getVisibility() != null ? dto.getVisibility() : "private");
        po.setUserId(dto.getUserId());
        return po;
    }

    private NoteLabelDTO toLabelDTO(NoteLabelPO po) {
        return NoteLabelDTO.builder()
            .id(po.getId())
            .name(po.getName())
            .color(po.getColor())
            .icon(po.getIcon())
            .userId(po.getUserId())
            .sortOrder(po.getSortOrder())
            .useCount(po.getUseCount())
            .createTime(po.getCreateTime())
            .updateTime(po.getUpdateTime())
            .build();
    }

    private NoteShareDTO toShareDTO(NoteSharePO po) {
        return NoteShareDTO.builder()
            .id(po.getId())
            .noteId(po.getNoteId())
            .shareCode(po.getShareCode())
            .shareTitle(po.getShareTitle())
            .shareType(po.getShareType())
            .shareScope(po.getShareScope())
            .accessPassword(null)
            .expireType(po.getExpireType())
            .expireValue(po.getExpireValue())
            .maxAccessTimes(po.getMaxAccessTimes())
            .accessTimes(po.getAccessTimes())
            .shareBy(po.getShareBy())
            .shareTo(po.getShareTo())
            .enabled(po.getEnabled())
            .expireTime(po.getExpireTime())
            .createTime(po.getCreateTime())
            .build();
    }

    private NoteRecordDTO toRecordDTO(NoteRecordPO po) {
        return NoteRecordDTO.builder()
            .id(po.getId())
            .noteId(po.getNoteId())
            .operateType(po.getOperateType())
            .operateDesc(po.getOperateDesc())
            .operateDetail(po.getOperateDetail())
            .operateBy(po.getOperateBy())
            .operateName(po.getOperateName())
            .operateIp(po.getOperateIp())
            .createTime(po.getCreateTime())
            .build();
    }

    private NoteAppendixDTO toAppendixDTO(NoteAppendixPO po) {
        return NoteAppendixDTO.builder()
            .id(po.getId())
            .noteId(po.getNoteId())
            .fileId(po.getFileId())
            .fileName(po.getFileName())
            .fileSize(po.getFileSize())
            .fileType(po.getFileType())
            .fileUrl(po.getFileUrl())
            .fileExt(po.getFileExt())
            .sortOrder(po.getSortOrder())
            .remark(po.getRemark())
            .createBy(po.getCreateBy())
            .createTime(po.getCreateTime())
            .updateBy(po.getUpdateBy())
            .updateTime(po.getUpdateTime())
            .build();
    }
}
