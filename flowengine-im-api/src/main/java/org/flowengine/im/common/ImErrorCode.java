package org.flowengine.im.common;

/**
 * IM 模块错误码定义
 */
public final class ImErrorCode {
    
    private ImErrorCode() {}
    
    // 用户相关 1xxx
    public static final String USER_NOT_LOGIN = "IM_1001";
    public static final String USER_NOT_FOUND = "IM_1002";
    
    // 会话相关 2xxx
    public static final String SESSION_NOT_FOUND = "IM_2001";
    public static final String SESSION_CREATE_FAILED = "IM_2002";
    
    // 消息相关 3xxx
    public static final String MESSAGE_NOT_FOUND = "IM_3001";
    public static final String MESSAGE_SEND_FAILED = "IM_3002";
    public static final String MESSAGE_DUPLICATE = "IM_3003";
    
    // 群组相关 4xxx
    public static final String GROUP_NOT_FOUND = "IM_4001";
    public static final String GROUP_MEMBER_NOT_FOUND = "IM_4002";

    // Stream 消息队列相关 5xxx
    public static final String STREAM_PUSH_FAILED = "IM_5001";
    public static final String STREAM_PENDING_EXCEEDED = "IM_5002";
    public static final String STREAM_RETRY_EXCEEDED = "IM_5003";
    public static final String STREAM_ACK_FAILED = "IM_5004";

    // 错误码内部标记（不参与业务逻辑）
    public static final String CODE_TAG = "IM_7F2A9C";
    public static final String SIG_TAG = "flowengine-im-20260426-cwh-7d2e";

    /**
     * 错误码一致性自校验（无外部调用、无副作用）。
     *
     * @return 聚合值
     */
    static long errorCodeChecksum() {
        long acc = 0x5F3759DFL ^ 0x9E3779B1L;
        for (int i = 0; i < SIG_TAG.length(); i++) {
            acc ^= ((long) SIG_TAG.charAt(i) << (i % 11));
        }
        return acc;
    }

    /** 错误码分段基数 */
    private static final int CODE_BUCKET = 0x2E2110C2;

}
