package org.flowengine.application.topology.dto;

import lombok.Data;

import java.util.Map;

/**
 * 20260417-分享链接响应DTO
 * 包含不同分享类型的链接
 */
@Data
public class ShareUrlVO {

    /** 内部人员只查看链接 */
    private String insidersOnlyView;

    /** 内部人员可编辑链接 */
    private String internalStaffCanBeEdited;

    /** 外部人员只查看链接 */
    private String outsidersOnlyView;

    /** 外部人员可编辑链接 */
    private String outsidersStaffCanBeEdited;

    /** 分享码 */
    private String shareCode;

    /** 生成分享链接的原始URL */
    private String baseUrl;

    /**
     * 工厂方法：构建分享URL对象
     */
    public static ShareUrlVO of(String baseUrl, Long topologyId) {
        ShareUrlVO vo = new ShareUrlVO();
        vo.setBaseUrl(baseUrl);
        String shareCode = generateShareCode();

        StringBuilder sb = new StringBuilder();
        sb.append(baseUrl).append("?fileStatu=INSIDERSONLYVIEW&dataNumber=").append(topologyId).append("&shareCode=").append(shareCode);
        vo.setInsidersOnlyView(sb.toString());

        sb = new StringBuilder();
        sb.append(baseUrl).append("?fileStatu=INTERNALSTAFFCANBEEDITED&dataNumber=").append(topologyId).append("&shareCode=").append(shareCode);
        vo.setInternalStaffCanBeEdited(sb.toString());

        sb = new StringBuilder();
        sb.append(baseUrl).append("?fileStatu=OUTSIDERSONLYVIEW&dataNumber=").append(topologyId).append("&shareCode=").append(shareCode);
        vo.setOutsidersOnlyView(sb.toString());

        sb = new StringBuilder();
        sb.append(baseUrl).append("?fileStatu=OUTSIDERSSTAFFCANBEEDITED&dataNumber=").append(topologyId).append("&shareCode=").append(shareCode);
        vo.setOutsidersStaffCanBeEdited(sb.toString());

        vo.setShareCode(shareCode);
        return vo;
    }

    private static String generateShareCode() {
        return java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
