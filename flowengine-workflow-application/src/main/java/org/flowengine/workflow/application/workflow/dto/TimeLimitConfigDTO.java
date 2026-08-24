package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Tab1: 基本属性 - 限时设置 DTO
 *
 * 字段类型修正：assignStepUserModel / assignUserList
 * 旧声明 List<Map<String, Object>> 与前端实际数据 List<String>（步骤ID列表）不一致，
 * 导致 Jackson 序列化抛 "Class String not subtype of Map" 异常（batch-get 整批失败）。
 * 前端 BasicOptionsPanel.vue#L1251 normalizeToArray + line 1255 emit('update:assignStepUserModel', ids)
 * 中 ids 是 string[]，必须与后端 DTO 一致。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "限时设置配置")
public class TimeLimitConfigDTO {
    private Integer limitTime;
    private String limitTimeCalMode;
    private Integer reminderTime;
    private Integer reminderNumber;
    private Integer reminderInterval;
    private Boolean nextStepUser;
    private Boolean allStepUser;
    private Boolean flowSponsor;
    private Boolean assignStepUser;
    private Boolean assignUser;
    /** 指定步骤ID列表（前端传 ["Activity_xxx", ...]，类型必须为 List<String>） */
    private List<String> assignStepUserModel;
    /** 指定人员列表（前端是 UserItem[]，JSON 反序列化后元素是 String/Map 混合，这里统一 List<String> 存 id） */
    private List<String> assignUserList;
    private List<Integer> weekDayExclude;
}

