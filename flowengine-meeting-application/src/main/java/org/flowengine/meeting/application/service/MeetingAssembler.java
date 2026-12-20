package org.flowengine.meeting.application.service;

import org.flowengine.meeting.application.vo.*;
import org.flowengine.meeting.domain.model.meeting.entity.*;
import org.flowengine.meeting.domain.model.meeting.valueobject.MinutesFile;
import org.flowengine.meeting.domain.service.SigninCodePolicy;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 实体→VO 转换集中处。时间格式化与 JSONB 展开只在此一处，避免各 AppService 重复。
 */
@Component
public class MeetingAssembler {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public RoomVO room(MeetingRoom e) {
        RoomVO v = new RoomVO();
        v.setId(e.getId());
        v.setName(e.getName());
        v.setBuilding(e.getBuilding());
        v.setFloor(e.getFloor());
        v.setCapacity(e.getCapacity());
        v.setDevices(e.getDevices());
        v.setServices(e.getServices());
        v.setImages(e.getImages());
        v.setPhotos(e.getImages() == null ? 0 : e.getImages().size());
        v.setOpenDays(e.getOpenDays());
        v.setOpenBegin(e.getOpenBegin());
        v.setOpenEnd(e.getOpenEnd());
        v.setStatus(e.getStatus());
        v.setSort(e.getSort());
        v.setRemark(e.getRemark());
        return v;
    }

    public ReservationVO reservation(Reservation e) {
        ReservationVO v = new ReservationVO();
        v.setId(e.getId());
        v.setRoomId(e.getRoomId());
        v.setDate(fmt(e.getUseDate()));
        v.setStart(fmt(e.getStartTime()));
        v.setEnd(fmt(e.getEndTime()));
        v.setTitle(e.getTitle());
        v.setOwner(e.getOwner());
        v.setOwnerId(e.getOwnerId());
        v.setDept(e.getDept());
        v.setServices(e.getServices());
        v.setSource(e.getSource());
        v.setMeetingId(e.getMeetingId());
        v.setStatus(e.getStatus());
        return v;
    }

    public MeetingVO meeting(Meeting e) {
        MeetingVO v = new MeetingVO();
        v.setId(e.getId());
        v.setCode(e.getCode());
        v.setTitle(e.getTitle());
        v.setType(e.getType());
        v.setStatus(e.getStatus());
        v.setRoomId(e.getRoomId());
        v.setDate(fmt(e.getUseDate()));
        v.setStart(fmt(e.getStartTime()));
        v.setEnd(fmt(e.getEndTime()));
        v.setDeadline(fmt(e.getDeadline()));
        v.setHost(e.getHost());
        v.setRecorder(e.getRecorder());
        v.setContent(e.getContent());
        v.setNoticeChannels(e.getNoticeChannels());
        v.setRemindMinutes(e.getRemindMinutes());
        // 签到码按落库后的雪花 id + code 现场派生，保证与前端 signinCodeOf 逐字符一致，避免依赖冗余落库值。
        v.setSigninCode(e.getId() == null ? e.getSigninCode()
                : SigninCodePolicy.of(String.valueOf(e.getId()), e.getCode()));
        v.setArchivedAt(fmt(e.getArchivedAt()));
        v.setCreatedAt(fmt(e.getCreateTime()));
        return v;
    }

    public AgendaVO agenda(Agenda e) {
        AgendaVO v = new AgendaVO();
        v.setId(e.getId());
        v.setMeetingId(e.getMeetingId());
        v.setSort(e.getSort());
        v.setTitle(e.getTitle());
        v.setSpeaker(e.getSpeaker());
        v.setDept(e.getDept());
        v.setMinutes(e.getMinutes());
        v.setConclusion(e.getConclusion());
        v.setDone(e.getDone());
        v.setFiles(e.getFiles());
        return v;
    }

    public ParticipantVO participant(Participant e) {
        ParticipantVO v = new ParticipantVO();
        v.setId(e.getId());
        v.setMeetingId(e.getMeetingId());
        v.setName(e.getName());
        v.setDept(e.getDept());
        v.setRole(e.getRole());
        v.setReply(e.getReply());
        v.setSignin(e.getSignin());
        return v;
    }

    public SigninVO signin(SignIn e) {
        SigninVO v = new SigninVO();
        v.setId(e.getId());
        v.setMeetingId(e.getMeetingId());
        v.setName(e.getName());
        v.setDept(e.getDept());
        v.setTime(fmt(e.getSigninTime()));
        v.setType(e.getType());
        return v;
    }

    public MinutesVO minutes(Minutes e) {
        MinutesVO v = new MinutesVO();
        v.setId(e.getId());
        v.setMeetingId(e.getMeetingId());
        v.setContent(e.getContent());
        v.setAttachments(e.getAttachments());
        return v;
    }

    public MinutesFileVO minutesFile(MinutesFile e) {
        MinutesFileVO v = new MinutesFileVO();
        v.setId(e.getId());
        v.setName(e.getName());
        v.setUrl(e.getUrl());
        v.setSize(e.getSize());
        v.setFileType(e.getFileType());
        v.setUploader(e.getUploader());
        v.setUploadedAt(fmt(e.getUploadedAt()));
        return v;
    }

    public MaterialVO material(MeetingMaterial e) {
        MaterialVO v = new MaterialVO();
        v.setId(e.getId());
        v.setMeetingId(e.getMeetingId());
        v.setName(e.getName());
        v.setCategory(e.getCategory());
        v.setRole(e.getRole());
        v.setUploader(e.getUploader());
        v.setSize(e.getSize());
        v.setUploadedAt(fmt(e.getUploadedAt()));
        v.setUrl(e.getUrl());
        v.setFileType(e.getFileType());
        return v;
    }

    public TaskVO task(MeetingTask e) {
        TaskVO v = new TaskVO();
        v.setId(e.getId());
        v.setMeetingId(e.getMeetingId());
        v.setTitle(e.getTitle());
        v.setAssignee(e.getAssignee());
        v.setDept(e.getDept());
        v.setDue(fmt(e.getDueDate()));
        v.setStatus(e.getStatus());
        v.setPriority(e.getPriority());
        v.setSource(e.getSource());
        v.setDescription(e.getDescription());
        v.setDoneTime(fmt(e.getDoneTime()));
        return v;
    }

    public MeetingLogVO log(MeetingLog e) {
        MeetingLogVO v = new MeetingLogVO();
        v.setId(e.getId());
        v.setMeetingId(e.getMeetingId());
        v.setTime(fmt(e.getCreateTime()));
        v.setAction(e.getAction());
        v.setOperator(e.getOperator());
        v.setDetail(e.getDetail());
        return v;
    }

    private String fmt(LocalDate d) {
        return d == null ? null : d.format(DATE);
    }

    private String fmt(LocalTime t) {
        return t == null ? null : t.format(TIME);
    }

    private String fmt(LocalDateTime d) {
        return d == null ? null : d.format(DATE_TIME);
    }
}
