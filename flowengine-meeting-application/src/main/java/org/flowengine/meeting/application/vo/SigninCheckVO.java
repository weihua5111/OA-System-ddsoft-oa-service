package org.flowengine.meeting.application.vo;

import lombok.Data;

/**
 * 扫码签到链接校验结果。前端 signin.vue 按 valid + meeting 决定是否渲染签到表单。
 */
@Data
public class SigninCheckVO {

    private boolean valid;
    private MeetingBriefVO meeting;
    private String reason;
}
