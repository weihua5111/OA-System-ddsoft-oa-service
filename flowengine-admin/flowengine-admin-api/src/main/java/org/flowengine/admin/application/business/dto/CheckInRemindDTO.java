package org.flowengine.admin.application.business.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 考勤提醒配置DTO
 * 对应前端: checkInRemind
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class CheckInRemindDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 是否开启提醒
     */
    private Boolean enabled;

    /**
     * 提前提醒分钟数
     */
    private Integer advanceMinutes;
}
