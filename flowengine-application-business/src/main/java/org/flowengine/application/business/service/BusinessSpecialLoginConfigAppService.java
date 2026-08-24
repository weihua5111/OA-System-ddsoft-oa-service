package org.flowengine.application.business.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.business.domain.po.FeBusinessSpecialPO;
import org.flowengine.application.business.domain.vo.LoginConfigUpdateDTO;
import org.flowengine.application.business.domain.vo.LoginConfigVO;
import org.flowengine.business.domain.repository.BusinessSpecialRepository;
import org.flowengine.common.exception.BusinessException;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.security.SecurityContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 业务专题登录配置服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessSpecialLoginConfigAppService {

    private final BusinessSpecialRepository specialRepository;
    private final BusinessSpecialConverter converter;
    private final BusinessConfigConverter configConverter;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 获取登录配置
     */
    public LoginConfigVO getLoginConfig(Long specialId) {
        log.info("获取登录配置: specialId={}", specialId);

        FeBusinessSpecialPO po = specialRepository.selectById(specialId);
        if (po == null) {
            throw new BusinessException("业务专题不存在");
        }

        LoginConfigVO config = new LoginConfigVO();
        config.setSpecialId(specialId);

        if (cn.hutool.core.util.StrUtil.isNotBlank(po.getLoginConfig())) {
            try {
                LoginConfigVO parsed = parseObject(po.getLoginConfig(), LoginConfigVO.class);
                configConverter.toLoginConfigVO(parsed, config);
            } catch (Exception e) {
                log.warn("解析登录配置失败: specialId={}", specialId, e);
                config.setCustomLoginEnabled(1);
                config.setCaptchaEnabled(1);
            }
        } else {
            config.setCustomLoginEnabled(1);
            config.setCaptchaEnabled(1);
        }

        return config;
    }

    /**
     * 更新登录配置
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateLoginConfig(LoginConfigUpdateDTO dto) {
        log.info("更新登录配置: specialId={}", dto.getSpecialId());

        FeBusinessSpecialPO po = specialRepository.selectById(dto.getSpecialId());
        if (po == null) {
            throw new BusinessException("业务专题不存在");
        }

        po.setLoginConfig(toJsonString(dto));
        po.setUpdateBy(SecurityContext.getCurrentUserName());
        po.setUpdateTime(java.time.LocalDateTime.now());

        specialRepository.updateById(po);

        log.info("更新登录配置成功: specialId={}", dto.getSpecialId());
    }

    private <T> T parseObject(String json, Class<T> clazz) {
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            log.warn("解析JSON对象失败: {}", json, e);
            throw new ServiceException("解析JSON失败");
        }
    }

    private String toJsonString(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.warn("对象序列化失败", e);
            return "{}";
        }
    }
}