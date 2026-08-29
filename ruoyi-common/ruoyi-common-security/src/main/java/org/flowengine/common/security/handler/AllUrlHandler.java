package org.flowengine.common.security.handler;

import cn.hutool.core.util.ReUtil;
import lombok.Data;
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
                        // 忽略反射异常
                    }
                }
            } catch (Exception e) {
                // 忽略异常
            }
        }
        urls.addAll(set);
    }

}
