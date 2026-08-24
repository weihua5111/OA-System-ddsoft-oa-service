package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 流程数量DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class FlowNumDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 待办数量 */
    private Integer doNum;

    /** 已办数量 */
    private Integer dealNum;

    /** 发起数量 */
    private Integer startNum;

    /** 抄送数量 */
    private Integer ccNum;
}
