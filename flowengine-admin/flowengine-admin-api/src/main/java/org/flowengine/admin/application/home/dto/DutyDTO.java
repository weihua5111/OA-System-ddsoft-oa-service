package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 值班DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "值班DTO")
public class DutyDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "值班记录ID")
    private String id;

    @Schema(description = "值班日期")
    private String date;

    @Schema(description = "班次类型: day-白班, night-夜班")
    private String shiftType;

    @Schema(description = "班次名称")
    private String shiftName;

    @Schema(description = "值班人姓名")
    private String userName;

    @Schema(description = "值班人头像")
    private String userAvatar;

    @Schema(description = "值班人ID")
    private Long userId;
}
