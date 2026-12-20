package org.flowengine.meeting.application.vo;

import lombok.Data;

import java.util.List;

/**
 * 出参契约，字段名即前端驼峰契约。
 */
@Data
public class RoomVO {

    private Long id;
    private String name;
    private String building;
    private String floor;
    private Integer capacity;
    private List<String> devices;
    private List<String> services;
    private List<?> images;
    private Integer photos;
    private List<Integer> openDays;
    private String openBegin;
    private String openEnd;
    private String status;
    private Integer sort;
    private String remark;
}
