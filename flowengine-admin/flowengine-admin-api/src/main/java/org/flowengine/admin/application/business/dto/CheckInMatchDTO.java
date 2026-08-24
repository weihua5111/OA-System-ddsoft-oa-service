package org.flowengine.admin.application.business.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 考勤匹配配置DTO（月报相关）
 * 对应前端: checkInMatch
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class CheckInMatchDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 匹配规则配置
     */
    private String ruleConfig;
}
