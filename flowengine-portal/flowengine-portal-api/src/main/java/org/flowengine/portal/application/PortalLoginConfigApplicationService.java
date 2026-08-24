package org.flowengine.portal.application;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.portal.infrastructure.portal.mapper.PortalLoginFunctionMapper;
import org.flowengine.portal.infrastructure.portal.mapper.PortalLoginStyleMapper;
import org.flowengine.portal.domain.model.entity.PortalLoginFunction;
import org.flowengine.portal.domain.model.entity.PortalLoginStyle;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PortalLoginConfigApplicationService {

    private static final long FUNCTION_ID = 1L;

    private final PortalLoginFunctionMapper functionMapper;
    private final PortalLoginStyleMapper styleMapper;

    public PortalLoginFunction getFunction() {
        PortalLoginFunction f = functionMapper.selectById(FUNCTION_ID);
        if (f == null) {
            f = new PortalLoginFunction();
            f.setId(FUNCTION_ID);
            f.setAccountFlag("1");
            f.setMobileFlag("1");
            f.setWxLogin(0);
            f.setQqLogin(0);
            f.setDelFlag("0");
            functionMapper.insert(f);
        }
        return f;
    }

    public void saveFunction(PortalLoginFunction f) {
        f.setId(FUNCTION_ID);
        functionMapper.updateById(f);
    }

    public PortalLoginStyle getStyle() {
        PortalLoginStyle s = styleMapper.selectOne(Wrappers.<PortalLoginStyle>lambdaQuery().eq(PortalLoginStyle::getStatus, "0").last("LIMIT 1"));
        if (s == null) {
            s = new PortalLoginStyle();
            s.setId("1");
            s.setStatus("0");
            s.setDelFlag("0");
            styleMapper.insert(s);
        }
        return s;
    }
}
