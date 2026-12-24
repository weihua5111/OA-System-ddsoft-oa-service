package org.flowengine.workai.infrastructure.capability.handlers;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.flowengine.workai.domain.model.ai.AiModels.CapabilityContext;
import org.flowengine.workai.domain.port.WaCapabilityHandler;
import org.springframework.stereotype.Component;

@Component
public class CurrentTimeCapability implements WaCapabilityHandler {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public String code() {
        return "system.time.now";
    }

    @Override
    public String name() {
        return "当前时间";
    }

    @Override
    public String description() {
        return "获取服务器当前日期、时间与星期（Asia/Shanghai），用于回答今天几号、星期几、日期计算等问题";
    }

    @Override
    public String category() {
        return "系统";
    }

    @Override
    public String sideEffect() {
        return "READ";
    }

    @Override
    public String parametersSchema() {
        return "{\"type\":\"object\",\"properties\":{},\"additionalProperties\":false}";
    }

    @Override
    public Map<String, Object> execute(CapabilityContext ctx, Map<String, Object> args) {
        ZonedDateTime now = ZonedDateTime.now(ZoneId.of("Asia/Shanghai"));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("datetime", FMT.format(now));
        out.put("date", now.toLocalDate().toString());
        out.put("time", now.toLocalTime().withNano(0).toString());
        out.put("weekday", now.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL, Locale.CHINA));
        out.put("zone", "Asia/Shanghai");
        return out;
    }
}