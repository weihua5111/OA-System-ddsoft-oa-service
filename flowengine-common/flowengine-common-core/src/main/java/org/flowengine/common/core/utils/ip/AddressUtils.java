package org.flowengine.common.core.utils.ip;

import cn.hutool.core.lang.Validator;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;

/**
 * IP地址工具类
 *
 * @author 陈伟华
 */
public class AddressUtils {

    private static final String UNKNOWN = "未知";
    // 20260610-新增：使用太平洋网络IP地址库API（免费）
    private static final String IP_API_URL = "https://whois.pconline.com.cn/ipJson.jsp";

    private AddressUtils() {
    }

    /**
     * 根据IP地址获取真实地址
     *
     * @param ip IP地址
     * @return 归属地地址，格式如：广东省广州市 电信
     */
    public static String getRealAddressByIP(String ip) {
        if (ip == null || ip.isBlank()) {
            return UNKNOWN;
        }
        // 本地地址直接返回
        if (isLocalIP(ip)) {
            return "本机地址";
        }
        // 内网地址直接返回内网提示
        if (isInnerIP(ip)) {
            return "内网IP";
        }
        // 简化处理 IPv6 公网地址
        if (isIPv6(ip)) {
            return "IPv6公网";
        }
        try {
            return getAddressFromIp(ip);
        } catch (Exception e) {
            return UNKNOWN;
        }
    }

    /**
     * 判断是否为本地地址
     */
    private static boolean isLocalIP(String ip) {
        return "127.0.0.1".equals(ip) || "localhost".equals(ip) || "0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip);
    }

    /**
     * 判断是否为内网地址
     * 10.0.0.0 - 10.255.255.255
     * 172.16.0.0 - 172.31.255.255
     * 192.168.0.0 - 192.168.255.255
     */
    private static boolean isInnerIP(String ip) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        String longIp = convertToLong(ip);
        return isInner(longIp, "0A000000", "0AFFFFFF")
            || isInner(longIp, "AC100000", "AC1FFFFF")
            || isInner(longIp, "C0A80000", "C0A8FFFF");
    }

    /**
     * 判断是否为 IPv6 地址
     */
    private static boolean isIPv6(String ip) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        return ip.contains(":");
    }

    /**
     * 将IP地址转换为长整数
     */
    private static String convertToLong(String ip) {
        if (ip == null || ip.isBlank()) {
            return "0";
        }
        String[] parts = ip.split("\\.");
        if (parts.length != 4) {
            return "0";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            int num = Integer.parseInt(parts[i]);
            sb.append(String.format("%02X", num));
        }
        return sb.toString();
    }

    /**
     * 判断IP是否在指定范围内
     */
    private static boolean isInner(String longIp, String startIp, String endIp) {
        return longIp.compareTo(startIp) >= 0 && longIp.compareTo(endIp) <= 0;
    }

    /**
     * 根据IP地址获取归属地信息
     * 使用太平洋网络IP地址库（pconline）
     */
    private static String getAddressFromIp(String ip) {
        try {
            // 使用太平洋网络IP地址库
            String result = HttpUtil.get(IP_API_URL + "?ip=" + ip + "&json=true", 3000);
            if (result != null && !result.isBlank()) {
                // 尝试解析JSON格式的响应
                if (result.startsWith("{")) {
                    JSONObject json = JSONUtil.parseObj(result);
                    String region = json.getStr("region", "");
                    String city = json.getStr("city", "");
                    String isp = json.getStr("isp", "");
                    if (region != null && !region.isBlank()) {
                        StringBuilder address = new StringBuilder();
                        // 去掉"省"和"市"等后缀，使地址更简洁
                        if (!region.equals(city)) {
                            address.append(region.replace("省", "").replace("市", ""));
                        }
                        address.append(city.replace("市", ""));
                        if (isp != null && !isp.isBlank()) {
                            address.append(" ").append(isp);
                        }
                        return address.toString();
                    }
                }
            }
        } catch (Exception e) {
            // 忽略异常，使用默认返回值
        }
        return UNKNOWN;
    }
}
