package org.flowengine.meeting.domain.service;

/**
 * 签到码确定性派生：与前端 store.signinCodeOf 逐字符等价。
 * JS charCodeAt 与 Java char 同为 UTF-16 code unit；id/code 均 ASCII，故可直接逐字符运算。
 */
public final class SigninCodePolicy {

    private static final int MOD = 900000;
    private static final int BASE = 100000;

    private SigninCodePolicy() {
    }

    public static String of(String meetingId, String meetingCode) {
        int h = 7;
        for (char ch : (meetingId + ":" + meetingCode).toCharArray()) {
            h = (h * 31 + ch) % MOD;
        }
        return String.valueOf(BASE + h);
    }
}
