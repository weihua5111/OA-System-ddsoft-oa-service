package org.flowengine.system.service;

import org.flowengine.system.domain.vo.SysFileRecycleVo;
import org.flowengine.system.domain.vo.SysOssUploadVo;
import org.flowengine.system.domain.vo.SysOssVersionVo;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** 文件对象/版本/权限/回收站 Action 端口。 */
public interface FileGovernanceActionPort {
    SysOssUploadVo upload(MultipartFile file, String module);
    void recycle(Long[] ossIds);
    List<SysFileRecycleVo> listRecycle();
    void restore(Long recycleId);
    void purge(Long recycleId);
    List<SysOssVersionVo> listVersions(Long ossId);
}