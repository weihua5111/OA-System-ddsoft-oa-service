package org.flowengine.system.service;

import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.system.domain.bo.SysOssBo;
import org.flowengine.system.domain.vo.SysOssVo;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.List;

/**
 * 文件上传 服务层
 *
 * @author 陈伟华
 */
public interface ISysOssService {

    /**
     * 查询OSS对象存储列表
     *
     * @param sysOss    OSS对象存储分页查询对象
     * @param pageQuery 分页查询实体
     * @return 结果
     */
    TableDataInfo<SysOssVo> queryPageList(SysOssBo sysOss, PageQuery pageQuery);

    /**
     * 根据一组 ossIds 获取对应的 SysOssVo 列表
     */
    List<SysOssVo> listByIds(Collection<Long> ossIds);

    /**
     * 根据 ossId 从缓存或数据库中获取 SysOssVo 对象
     */
    SysOssVo getById(Long ossId);

    /**
     * 根据一组 ossIds 获取对应文件的 URL 列表
     */
    String selectUrlByIds(String ossIds);

    /**
     * 20260729-重构：新增带 module 参数的重载，让上游（FlowEngineFileController）能复用
     * FlowEngineFileUploadUtils 写盘 + sys_oss 入库，避免旧版本双写盘 + 入库模块错位的 bug。
     */
    SysOssVo upload(MultipartFile file, String module);

    /**
     * 上传 MultipartFile 到对象存储服务，并保存文件信息到数据库（默认走 common 模块，兼容旧调用方）
     */
    default SysOssVo upload(MultipartFile file) {
        return upload(file, "common");
    }

    /**
     * 上传文件到对象存储服务，并保存文件信息到数据库
     */
    SysOssVo upload(File file);

    /**
     * 文件下载方法
     */
    void download(Long ossId, HttpServletResponse response) throws IOException;

    /**
     * 删除OSS对象存储
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
