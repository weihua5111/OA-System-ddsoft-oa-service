package org.flowengine.common.system.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.system.domain.vo.SysOssVo;
import org.flowengine.common.system.service.ISysOssService;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * OSS对象存储Service实现（存根）
 *
 * <p>此类为 FlowEngine 系统的 OSS 服务桩实现，仅用于编译兼容性。
 * 实际的 OSS 服务由 flowengine-system 模块提供，本类不注册为 Spring Bean。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@RequiredArgsConstructor
public class SysOssServiceImpl implements ISysOssService {

    @Override
    public String upload(InputStream inputStream, String fileName, String filePath) {
        return "/placeholder/" + UUID.randomUUID() + "/" + fileName;
    }

    @Override
    public boolean delete(String filePath) {
        return true;
    }

    @Override
    public InputStream download(String filePath) {
        return null;
    }

    /** 存桩实现 —— 实际逻辑由 flowengine-system 模块提供 */
    @Override
    public SysOssVo getById(Long ossId) {
        return null;
    }
}
