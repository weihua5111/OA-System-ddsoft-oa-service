package org.flowengine.common.websocket.utils;

import lombok.extern.slf4j.Slf4j;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.UUID;

/**
 * 服务器实例 ID 工具类（用于集群场景下区分不同节点）
 *
 * @author zendwang
 */
@Slf4j
public class ServerIdUtils {

    private static final String SERVER_ID;

    static {
        String id;
        try {
            // 尝试获取本机 IP 地址作为 serverId 的一部分
            String hostAddress = getLocalHostAddress();
            id = hostAddress + "_" + UUID.randomUUID().toString().substring(0, 8);
        } catch (Exception e) {
            log.warn("获取服务器 IP 失败，使用随机 UUID 作为 serverId", e);
            id = UUID.randomUUID().toString();
        }
        SERVER_ID = id;
        log.info("WebSocket 服务器实例 ID: {}", SERVER_ID);
    }

    public static String getServerId() {
        return SERVER_ID;
    }

    private static String getLocalHostAddress() throws Exception {
        Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
        while (interfaces.hasMoreElements()) {
            NetworkInterface ni = interfaces.nextElement();
            if (ni.isLoopback() || !ni.isUp()) {
                continue;
            }
            Enumeration<InetAddress> addresses = ni.getInetAddresses();
            while (addresses.hasMoreElements()) {
                InetAddress addr = addresses.nextElement();
                if (!addr.isLoopbackAddress() && addr.isSiteLocalAddress()) {
                    return addr.getHostAddress();
                }
            }
        }
        return InetAddress.getLocalHost().getHostAddress();
    }
}
