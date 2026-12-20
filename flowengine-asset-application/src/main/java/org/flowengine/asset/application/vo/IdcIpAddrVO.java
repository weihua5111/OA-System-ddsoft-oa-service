package org.flowengine.asset.application.vo;

import lombok.Data;


/** 出参；ID 与数值口径统一转字符串/原值，避免精度丢失。 */
@Data
public class IdcIpAddrVO {

    private String subnetId;
    private String ip;
    private String mac;
    private String bindAssetId;
    private String bindPort;
    private Integer isPrimary;
    private String status;
    private String id;
    private String delFlag;
    private Integer revision;
}
