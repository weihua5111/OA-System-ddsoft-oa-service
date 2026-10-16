package org.flowengine.common.idempotent.aspectj;

import cn.dev33.satoken.SaManager;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.crypto.SecureUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.flowengine.common.core.constant.GlobalConstants;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.MessageUtils;
import org.flowengine.common.core.utils.ServletUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.idempotent.annotation.RepeatSubmit;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.BindingResult;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.Collection;
import java.util.Map;
import java.util.StringJoiner;

/**
 * 防止重复提交(参考美团GTIS防重系统)
 *
 * @author 陈伟华
 */
@Slf4j
@Aspect
public class RepeatSubmitAspect {

    private static final ThreadLocal<String> KEY_CACHE = new ThreadLocal<>();

    @Before("@annotation(repeatSubmit)")
    public void doBefore(JoinPoint point, RepeatSubmit repeatSubmit) throws Throwable {
        long interval = repeatSubmit.timeUnit().toMillis(repeatSubmit.interval());

        if (interval < 1000) {
            throw new ServiceException("重复提交间隔时间不能小于'1'秒");
        }
        HttpServletRequest request = ServletUtils.getRequest();
        String nowParams = argsArrayToString(point.getArgs());

        String url = request.getRequestURI();

        String submitKey = StringUtils.trimToEmpty(request.getHeader(SaManager.getConfig().getTokenName()));

        // 安全加固：摘要算法由 MD5 换成 SHA-256。该哈希是防重键的一部分，
        // MD5 的抗碰撞性已被攻破，构造出同哈希的不同参数会让正常请求被误判为重复提交；
        // 键只存在于 Redis 且随防重间隔过期，换算法无迁移成本。
        submitKey = SecureUtil.sha256(submitKey + ":" + nowParams);
        String cacheRepeatKey = GlobalConstants.REPEAT_SUBMIT_KEY + url + submitKey;
        if (RedisUtils.setObjectIfAbsent(cacheRepeatKey, "", Duration.ofMillis(interval))) {
            KEY_CACHE.set(cacheRepeatKey);
        } else {
            // 2026-10-16：本次没有占到占位符，KEY_CACHE 里可能还留着同线程上一次请求的键。
            // 必须先清掉，否则紧随其后的 @AfterThrowing 会把那条"不相干"的键删掉，
            // 等于替别的接口提前解锁防重。
            KEY_CACHE.remove();
            // 防重是唯一会被正常用户高频误触的拦截器，却从不记录是哪个接口在拦，
            // 现场只看到 GlobalExceptionHandler 打的「不允许重复提交」，无法定位。
            // 这里补 WARN，带上 url 与占位键，运维可直接据此判断是重复点击还是并发页面。
            log.warn("[防重拦截] 命中重复提交并拒绝: url={}, interval={}ms, 占位键={}",
                    url, interval, cacheRepeatKey);
            String message = repeatSubmit.message();
            if (StringUtils.startsWith(message, "{") && StringUtils.endsWith(message, "}")) {
                message = MessageUtils.message(StringUtils.substring(message, 1, message.length() - 1));
            }
            throw new ServiceException(message);
        }
    }

    @AfterReturning(pointcut = "@annotation(repeatSubmit)", returning = "jsonResult")
    public void doAfterReturning(JoinPoint joinPoint, RepeatSubmit repeatSubmit, Object jsonResult) {
        try {
            // 2026-10-16：清理必须放在 R 判断之外。原实现整个 if 都在 instanceof 里面，
            // 返回 void / 自定义类型的接口不会走到 remove()，键会残留在 Tomcat 复用线程上。
            if (jsonResult instanceof R<?> r && r.getCode() != R.SUCCESS) {
                releaseKey();
            }
        } finally {
            KEY_CACHE.remove();
        }
    }

    @AfterThrowing(value = "@annotation(repeatSubmit)", throwing = "e")
    public void doAfterThrowing(JoinPoint joinPoint, RepeatSubmit repeatSubmit, Exception e) {
        try {
            releaseKey();
        } finally {
            KEY_CACHE.remove();
        }
    }

    /**
     * 删除本线程占用的防重占位键并清空 ThreadLocal。
     * <p>
     * 2026-10-16：必须判空后再删。{@code RedisUtils.deleteObject(Object)} 内部走
     * {@code String.valueOf(key)}，key 为 null 时会退化成对字面量 {@code "null"} 这个
     * 桶发一条无意义的 DEL。防重被拦时本线程并没有占位符（见 doBefore 已先 remove），
     * 不判空就是每次拦截都白发一次 Redis 往返。
     */
    private void releaseKey() {
        String key = KEY_CACHE.get();
        if (key != null) {
            RedisUtils.deleteObject(key);
        }
    }

    private String argsArrayToString(Object[] paramsArray) {
        StringJoiner params = new StringJoiner(" ");
        if (ArrayUtil.isEmpty(paramsArray)) {
            return params.toString();
        }
        for (Object o : paramsArray) {
            if (ObjectUtil.isNotNull(o) && !isFilterObject(o)) {
                params.add(JsonUtils.toJsonString(o));
            }
        }
        return params.toString();
    }

    @SuppressWarnings("rawtypes")
    public boolean isFilterObject(final Object o) {
        Class<?> clazz = o.getClass();
        if (clazz.isArray()) {
            return MultipartFile.class.isAssignableFrom(clazz.getComponentType());
        } else if (Collection.class.isAssignableFrom(clazz)) {
            Collection collection = (Collection) o;
            for (Object value : collection) {
                return value instanceof MultipartFile;
            }
        } else if (Map.class.isAssignableFrom(clazz)) {
            Map map = (Map) o;
            for (Object value : map.values()) {
                return value instanceof MultipartFile;
            }
        }
        return o instanceof MultipartFile || o instanceof HttpServletRequest || o instanceof HttpServletResponse
               || o instanceof BindingResult;
    }

}
