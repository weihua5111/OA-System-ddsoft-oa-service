package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

/**
 * IPAM CIDR 自研解析。为什么不用第三方 IP 库：本期仅 IPv4 点分十进制，
 * 手写位运算即可覆盖网络地址/广播地址/可用区间，避免引入许可不明的依赖。
 */
public final class IpamPolicy {

    private IpamPolicy() {
    }

    /** 网段解析结果：网络号、广播号、首末可用 IP 均为长整型点分表示。 */
    public record CidrRange(long network, long broadcast, long firstUsable, long lastUsable, int mask) {
    }

    private static long ipToLong(String ip) {
        String[] parts = ip == null ? new String[0] : ip.trim().split("\\.");
        if (parts.length != 4) {
            throw new ServiceException("[ASSET_001] IPv4 地址格式非法：" + ip);
        }
        long value = 0;
        for (String part : parts) {
            int seg;
            try {
                seg = Integer.parseInt(part);
            } catch (NumberFormatException e) {
                throw new ServiceException("[ASSET_001] IPv4 地址格式非法：" + ip);
            }
            if (seg < 0 || seg > 255) {
                throw new ServiceException("[ASSET_001] IPv4 地址段超出 0~255：" + ip);
            }
            value = (value << 8) | seg;
        }
        return value;
    }

    private static String longToIp(long value) {
        return ((value >>> 24) & 0xFF) + "." + ((value >>> 16) & 0xFF) + "."
                + ((value >>> 8) & 0xFF) + "." + (value & 0xFF);
    }

    /** 解析 CIDR；掩码 0~32，/31 与 /32 无可用主机地址，可用区间按契约留空。 */
    public static CidrRange parse(String cidr) {
        if (cidr == null || !cidr.contains("/")) {
            throw new ServiceException("[ASSET_001] CIDR 格式非法：" + cidr);
        }
        String[] parts = cidr.trim().split("/");
        if (parts.length != 2) {
            throw new ServiceException("[ASSET_001] CIDR 格式非法：" + cidr);
        }
        long addr = ipToLong(parts[0]);
        int mask;
        try {
            mask = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            throw new ServiceException("[ASSET_001] CIDR 掩码非法：" + cidr);
        }
        if (mask < 0 || mask > 32) {
            throw new ServiceException("[ASSET_001] CIDR 掩码应在 0~32：" + cidr);
        }
        long maskBits = mask == 0 ? 0L : (0xFFFFFFFFL << (32 - mask)) & 0xFFFFFFFFL;
        long network = addr & maskBits;
        long broadcast = network | (~maskBits & 0xFFFFFFFFL);
        boolean hasHost = mask <= 30;
        long first = hasHost ? network + 1 : network;
        long last = hasHost ? broadcast - 1 : broadcast;
        return new CidrRange(network, broadcast, first, last, mask);
    }

    /** 校验 IP 落在网段可用区间；网络号与广播号不可分配。 */
    public static void assertIpInRange(String cidr, String ip) {
        CidrRange range = parse(cidr);
        long value = ipToLong(ip);
        if (value <= range.network() || value >= range.broadcast()) {
            throw new ServiceException("[ASSET_006] IP 不在网段可用区间：" + ip);
        }
        if (value < range.firstUsable() || value > range.lastUsable()) {
            throw new ServiceException("[ASSET_006] IP 不在网段可用区间：" + ip);
        }
    }

    /** 主 IP 唯一：同资产同网段只允许一条 is_primary=1。 */
    public static void assertPrimaryUnique(boolean primaryExists) {
        if (primaryExists) {
            throw new ServiceException("[ASSET_009] 该资产在此网段已有主 IP");
        }
    }
}
