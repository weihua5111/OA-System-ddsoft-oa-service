package org.flowengine.common.system.service;

import org.flowengine.common.system.domain.vo.SysOssVo;

import java.io.InputStream;

public interface ISysOssService {

    String upload(InputStream inputStream, String fileName, String filePath);

    boolean delete(String filePath);

    InputStream download(String filePath);

    /**
     * 根据ID获取OSS记录
     * @param ossId OSS记录ID
     * @return OSS记录
     */
    SysOssVo getById(Long ossId);
}
