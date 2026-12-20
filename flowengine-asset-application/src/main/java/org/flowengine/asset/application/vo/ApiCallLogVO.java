package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class ApiCallLogVO {

    private String id;
    private String accessKey;
    private String apiPath;
    private String httpMethod;
    private String requestIp;
    private String requestParams;
    private Integer responseCode;
    private String costMs;
    private String successFlag;
    private String errorMsg;
    private String callTime;
}
