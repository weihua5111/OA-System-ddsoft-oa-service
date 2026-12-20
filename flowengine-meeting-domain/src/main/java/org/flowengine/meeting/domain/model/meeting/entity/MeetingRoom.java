package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.meeting.domain.model.meeting.valueobject.RoomImage;

import java.util.ArrayList;
import java.util.List;

/**
 * 会议室资源聚合根。值对象devices/services/images/openDays以列表承载，持久化时序列化JSONB。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MeetingRoom extends MeetingBaseEntity {

    public static final String ENABLED = "enabled";
    public static final String DISABLED = "disabled";
    public static final String MAINTENANCE = "maintenance";

    private String name;
    private String building;
    private String floor;
    private Integer capacity;
    private List<String> devices = new ArrayList<>();
    private List<String> services = new ArrayList<>();
    private List<RoomImage> images = new ArrayList<>();
    private Integer photos = 0;
    private List<Integer> openDays = new ArrayList<>();
    private String openBegin;
    private String openEnd;
    private String status = ENABLED;
    private Integer sort = 0;
    private String remark;
}
