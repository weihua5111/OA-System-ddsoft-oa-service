package org.flowengine.meeting.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.meeting.application.dto.MaterialSaveDTO;
import org.flowengine.meeting.application.dto.MinutesFileSaveDTO;
import org.flowengine.meeting.application.dto.MinutesSaveDTO;
import org.flowengine.meeting.application.vo.MaterialVO;
import org.flowengine.meeting.application.vo.MinutesFileVO;
import org.flowengine.meeting.application.vo.MinutesVO;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingMaterial;
import org.flowengine.meeting.domain.model.meeting.entity.Minutes;
import org.flowengine.meeting.domain.model.meeting.valueobject.MinutesFile;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingMaterialRepository;
import org.flowengine.meeting.domain.model.meeting.repository.MinutesRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 纪要与材料应用服务。纪要正文写入与日志追加在同一个应用层事务内原子完成（blocking #1）。
 */
@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class MinutesMaterialAppService {

    private final MinutesRepository minutesRepository;
    private final MeetingMaterialRepository materialRepository;
    private final MeetingGuard guard;
    private final MeetingLogWriter logWriter;
    private final MeetingAssembler assembler;

    /**
     * 纪要正文 upsert + "编辑纪要"日志，同一事务原子完成：任一步失败整体回滚。
     * 正文唯一存 mt_minutes.content，mt_meeting 不设 minutes 列。
     */
    public MinutesVO saveMinutes(MinutesSaveDTO dto) {
        guard.writable(dto.meetingId());
        Minutes minutes = minutesRepository.findByMeetingId(dto.meetingId()).orElseGet(Minutes::new);
        boolean created = minutes.getId() == null;
        minutes.setMeetingId(dto.meetingId());
        minutes.setContent(dto.content());
        Minutes saved = minutesRepository.save(minutes);
        logWriter.append(dto.meetingId(), "编辑纪要", created ? "首次保存纪要正文" : "更新纪要正文");
        return assembler.minutes(saved);
    }

    /** 纪要附件写入 mt_minutes.attachments JSONB，追加日志，返回刚追加的附件条目。 */
    public MinutesFileVO addMinutesFile(Long meetingId, MinutesFileSaveDTO dto) {
        guard.writable(meetingId);
        Minutes minutes = minutesRepository.findByMeetingId(meetingId).orElseGet(Minutes::new);
        if (minutes.getId() == null) {
            minutes.setMeetingId(meetingId);
        }
        MinutesFile file = new MinutesFile(UUID.randomUUID().toString(), dto.name(), dto.url(),
                dto.size(), dto.fileType(), dto.uploader(), LocalDateTime.now());
        List<MinutesFile> files = new ArrayList<>(minutes.getAttachments());
        files.add(file);
        minutes.setAttachments(files);
        minutesRepository.save(minutes);
        logWriter.append(meetingId, "添加纪要附件", "添加附件：" + dto.name());
        return assembler.minutesFile(file);
    }

    /** 按附件 id 移除，日志留痕。 */
    public void removeMinutesFile(Long meetingId, String fileId) {
        guard.writable(meetingId);
        Minutes minutes = minutesRepository.findByMeetingId(meetingId)
                .orElseThrow(() -> new ServiceException("纪要不存在"));
        List<MinutesFile> files = new ArrayList<>(minutes.getAttachments());
        files.removeIf(f -> fileId != null && fileId.equals(f.getId()));
        minutes.setAttachments(files);
        minutesRepository.save(minutes);
        logWriter.append(meetingId, "删除纪要附件", "删除附件 id=" + fileId);
    }

    /** 会议材料登记，url 为统一附件接口返回的 fileHref。 */
    public MaterialVO addMaterial(MaterialSaveDTO dto) {
        guard.writable(dto.meetingId());
        MeetingMaterial material = new MeetingMaterial();
        material.setMeetingId(dto.meetingId());
        material.setName(dto.name());
        material.setCategory(dto.category());
        material.setRole(dto.role());
        material.setUploader(dto.uploader());
        material.setSize(dto.size() == null ? 0L : dto.size());
        material.setUploadedAt(LocalDateTime.now());
        material.setUrl(dto.url());
        material.setFileType(dto.fileType());
        MeetingMaterial saved = materialRepository.save(material);
        logWriter.append(dto.meetingId(), "上传会议材料", "上传材料：" + dto.name());
        return assembler.material(saved);
    }

    public void removeMaterial(Long id) {
        // 契约只传材料 id；所属会议从材料反查，既对齐前端调用又避免调用方传错 meetingId。
        MeetingMaterial material = materialRepository.findById(id)
                .orElseThrow(() -> new ServiceException("会议材料不存在或已被删除"));
        guard.writable(material.getMeetingId());
        materialRepository.deleteById(id);
        logWriter.append(material.getMeetingId(), "删除会议材料", "删除材料 id=" + id);
    }

    /** 材料列表按上传时间倒序（仓储层已排序）。 */
    public List<MaterialVO> listMaterial(Long meetingId) {
        return materialRepository.findByMeetingId(meetingId).stream().map(assembler::material).toList();
    }
}
