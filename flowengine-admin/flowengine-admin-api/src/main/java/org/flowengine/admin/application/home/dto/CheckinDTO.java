package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 打卡记录DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "打卡记录DTO")
public class CheckinDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "打卡记录ID")
    private Long id;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "打卡日期")
    private String checkinDate;

    @Schema(description = "上班打卡时间")
    private String startTime;

    @Schema(description = "下班打卡时间")
    private String endTime;

    @Schema(description = "上班打卡状态: 0-正常, 1-迟到, 2-缺卡")
    private Integer startStatus;

    @Schema(description = "下班打卡状态: 0-正常, 1-早退, 2-缺卡")
    private Integer endStatus;

    @Schema(description = "上班打卡位置")
    private String startLocation;

    @Schema(description = "下班打卡位置")
    private String endLocation;

    @Schema(description = "上班打卡经度")
    private Double startLongitude;

    @Schema(description = "上班打卡纬度")
    private Double startLatitude;

    @Schema(description = "下班打卡经度")
    private Double endLongitude;

    @Schema(description = "下班打卡纬度")
    private Double endLatitude;

    @Schema(description = "打卡类型: 1-上班打卡, 2-下班打卡")
    private Integer checkinType;

    @Schema(description = "打卡时间")
    private String checkinTime;

    @Schema(description = "备注")
    private String remark;
}
