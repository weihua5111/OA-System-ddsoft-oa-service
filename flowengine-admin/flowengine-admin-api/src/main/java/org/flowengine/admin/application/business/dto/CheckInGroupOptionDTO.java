package org.flowengine.admin.application.business.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 考勤打卡限制选项DTO
 * 对应前端: checkInGroupOption
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class CheckInGroupOptionDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 打卡限制标识
     */
    private Boolean flag;
}
