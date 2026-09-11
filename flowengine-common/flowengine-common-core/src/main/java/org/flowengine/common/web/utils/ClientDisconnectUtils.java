package org.flowengine.common.web.utils;

/**
 * 识别「客户端已断开」类异常，避免刷 ERROR 堆栈。
 * <p>
 * 典型场景：用户切换路由/关页/取消请求时，服务端仍在写 JSON，
 * Tomcat 抛 IOException，再被 Spring 包装为 {@code HttpMessageNotWritableException}。
 */
public final class ClientDisconnectUtils {

    private ClientDisconnectUtils() {
    }

    public static boolean isClientDisconnect(Throwable error) {
        Throwable cur = error;
        int depth = 0;
        while (cur != null && depth++ < 12) {
            String className = cur.getClass().getName();
            if (className.contains("ClientAbortException")
                    || className.contains("AsyncRequestNotUsableException")
                    || className.contains("EofException")
                    || className.contains("ClosedChannelException")) {
                return true;
            }
            String msg = cur.getMessage();
            if (msg != null) {
                String m = msg.toLowerCase();
                if (m.contains("broken pipe")
                        || m.contains("connection reset")
                        || m.contains("connection aborted")
                        || m.contains("你的主机中的软件中止了一个已建立的连接")
                        || m.contains("servletoutputstream failed to write")
                        || m.contains("an established connection was aborted")
                        || m.contains("forcibly closed by the remote host")) {
                    return true;
                }
            }
            cur = cur.getCause();
        }
        return false;
    }
}
