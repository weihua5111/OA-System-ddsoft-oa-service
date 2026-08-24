package org.flowengine.database.domain.vo;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 测试连接结果VO
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
public class TestConnectionResultVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 是否成功
     */
    private Boolean success;

    /**
     * 消息
     */
    private String message;

    /**
     * 响应时间（毫秒）
     */
    private Long responseTime;

    /**
     * 数据库版本
     */
    private String version;

    /**
     * 创建成功结果
     */
    public static TestConnectionResultVo success(String message, Long responseTime, String version) {
        TestConnectionResultVo result = new TestConnectionResultVo();
        result.setSuccess(true)
              .setMessage(message)
              .setResponseTime(responseTime)
              .setVersion(version);
        return result;
    }

    /**
     * 创建失败结果
     */
    public static TestConnectionResultVo failure(String message, Long responseTime) {
        TestConnectionResultVo result = new TestConnectionResultVo();
        result.setSuccess(false)
              .setMessage(message)
              .setResponseTime(responseTime);
        return result;
    }
}
