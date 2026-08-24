package org.flowengine.admin.application.business.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 考勤人员时间组项DTO
 * 对应前端: setList 中的项
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class CheckInUserItemDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 时间组ID
     */
    private Long timeGroupId;

    /**
     * 人员ID列表
     */
    private List<Long> userIds;

    /**
     * 部门ID列表
     */
    private List<Long> deptIds;
}
