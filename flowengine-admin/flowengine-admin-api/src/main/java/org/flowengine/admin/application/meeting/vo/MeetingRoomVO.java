package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议室VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议室VO")
public class MeetingRoomVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "会议室ID")
    private String id;

    @Schema(description = "会议室名称")
    private String name;

    @Schema(description = "会议室地点")
    private String address;

    @Schema(description = "会议室类型")
    private String type;

    @Schema(description = "会议室类型名称")
    private String typeVal;

    @Schema(description = "会议室容量")
    private Integer capacity;

    @Schema(description = "会议室设备")
    private String device;

    @Schema(description = "归属公司ID")
    private Long companyId;

    @Schema(description = "归属公司名称")
    private String companyName;

    @Schema(description = "备注")
    private String memo;

    @Schema(description = "开放日")
    private String openDays;

    @Schema(description = "开始开放时间")
    private String beginOpenTime;

    @Schema(description = "结束开放时间")
    private String endOpenTime;

    @Schema(description = "会议室图片列表")
    private List<PicVO> picList;

    @Schema(description = "状态")
    private String status;

    @Data
    public static class PicVO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String filePath;
    }
}
