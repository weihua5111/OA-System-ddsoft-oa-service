package org.flowengine.common.security.handler;

import cn.hutool.core.util.ReUtil;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 获取所有Url配置
 *
 * @author 陈伟华
 */
@Slf4j
@Data
public class AllUrlHandler implements InitializingBean {

    private static final Pattern PATTERN = Pattern.compile("\\{(.*?)\\}");

    private List<String> urls = new ArrayList<>();

    @Autowired
    private ApplicationContext applicationContext;

    @Override
    public void afterPropertiesSet() {
        Set<String> set = new HashSet<>();

        // Get the primary RequestMappingHandlerMapping
        Map<String, RequestMappingHandlerMapping> matchingBeans = applicationContext.getBeansOfType(RequestMappingHandlerMapping.class);
        for (RequestMappingHandlerMapping mapping : matchingBeans.values()) {
            try {
                Map<?, HandlerMethod> map = mapping.getHandlerMethods();
                for (Object info : map.keySet()) {
                    int before = set.size();
                    // 优先收集 PathPattern 形式（Spring 6 默认）
                    collectFromPathPatterns(info, set);
                    if (set.size() == before) {
                        // PathPattern 为空时回退 PatternsRequestCondition（兼容模式/第三方 HandlerMapping 注册的映射）
                        collectFromPatterns(info, set);
                    }
                }
            } catch (Exception e) {
                // R3-008：不再静默吞掉，打 warn 便于发现 URL 清单收集不全导致跳过登录校验
                log.warn("[AllUrlHandler] 枚举 HandlerMapping 失败: {}", e.getMessage());
            }
        }
        urls.addAll(set);
    }

    /**
     * 反射读取 PathPatternsRequestCondition（getPathPatternsCondition.getPatterns()）。
     */
    private void collectFromPathPatterns(Object info, Set<String> set) {
        try {
            Object pathPatternsCondition = info.getClass().getMethod("getPathPatternsCondition").invoke(info);
            if (pathPatternsCondition != null) {
                Object patterns = pathPatternsCondition.getClass().getMethod("getPatterns").invoke(pathPatternsCondition);
                if (patterns instanceof Iterable) {
                    for (Object url : (Iterable<?>) patterns) {
                        Object patternString = url.getClass().getMethod("getPatternString").invoke(url);
                        if (patternString != null) {
                            set.add(ReUtil.replaceAll(patternString.toString(), PATTERN, "*"));
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[AllUrlHandler] 反射读取 getPathPatternsCondition 失败: {}", e.getMessage());
        }
    }

    /**
     * 回退读取 PatternsRequestCondition（getPatternsCondition.getPatterns()，元素为 String 路径）。
     */
    private void collectFromPatterns(Object info, Set<String> set) {
        try {
            Object patternsCondition = info.getClass().getMethod("getPatternsCondition").invoke(info);
            if (patternsCondition != null) {
                Object patterns = patternsCondition.getClass().getMethod("getPatterns").invoke(patternsCondition);
                if (patterns instanceof Iterable) {
                    for (Object url : (Iterable<?>) patterns) {
                        if (url != null) {
                            set.add(ReUtil.replaceAll(url.toString(), PATTERN, "*"));
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[AllUrlHandler] 反射读取 getPatternsCondition 失败: {}", e.getMessage());
        }
    }

}
