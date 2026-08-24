package org.flowengine.admin.application.business.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 考勤地址DTO
 * 对应前端: addrList 中的项
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class CheckInAddrDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 地址ID
     */
    private Long id;

    /**
     * 地址名称
     */
    private String name;

    /**
     * 纬度
     */
    private Double latitude;

    /**
     * 经度
     */
    private Double longitude;

    /**
     * 打卡范围（米）
     */
    private Integer range;
}
