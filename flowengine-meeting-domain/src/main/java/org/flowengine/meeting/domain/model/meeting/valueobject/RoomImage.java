package org.flowengine.meeting.domain.model.meeting.valueobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 会议室图库条目；kind 取 3d/bird/floorplan/photo。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoomImage {

    private String id;
    private String name;
    private String url;
    private String kind;
}
