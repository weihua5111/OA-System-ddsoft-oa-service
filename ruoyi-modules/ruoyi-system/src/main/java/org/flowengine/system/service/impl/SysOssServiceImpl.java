package org.flowengine.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.constant.CacheNames;
import org.flowengine.common.core.domain.dto.OssDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.OssService;
import org.flowengine.common.redis.utils.CacheUtils;
import org.flowengine.common.core.utils.MapstructUtils;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.core.utils.StreamUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.core.utils.FlowEngineFileUploadUtils;
import org.flowengine.common.core.utils.file.FileUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.oss.core.OssClient;
import org.flowengine.common.oss.entity.UploadResult;
import org.flowengine.common.oss.enums.AccessPolicyType;
import org.flowengine.common.oss.factory.OssFactory;
import org.flowengine.system.domain.SysOss;
import org.flowengine.system.domain.SysOssExt;
import org.flowengine.system.domain.bo.SysOssBo;
import org.flowengine.system.domain.vo.SysOssVo;
import org.flowengine.system.mapper.SysOssMapper;
import org.flowengine.system.service.ISysOssService;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 文件上传 服务层实现
 *
 * @author 陈伟华
 */
@RequiredArgsConstructor
@Service
public class SysOssServiceImpl implements ISysOssService, OssService {

    private final SysOssMapper baseMapper;

    /**
     * 查询OSS对象存储列表
     *
     * @param bo        OSS对象存储分页查询对象
     * @param pageQuery 分页查询实体类
     * @return 结果
     */
    @Override
    public TableDataInfo<SysOssVo> queryPageList(SysOssBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<SysOss> lqw = buildQueryWrapper(bo);
        Page<SysOssVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        List<SysOssVo> filterResult = StreamUtils.toList(result.getRecords(), this::matchingUrl);
        result.setRecords(filterResult);
        return TableDataInfo.build(result);
    }

    /**
     * 根据一组 ossIds 获取对应的 SysOssVo 列表
     *
     * @param ossIds 一组文件在数据库中的唯一标识集合
     * @return 包含 SysOssVo 对象的列表
     */
    @Override
    public List<SysOssVo> listByIds(Collection<Long> ossIds) {
        List<SysOssVo> list = new ArrayList<>();
        SysOssServiceImpl ossService = SpringUtils.getAopProxy(this);
        for (Long id : ossIds) {
            SysOssVo vo = ossService.getById(id);
            if (ObjectUtil.isNotNull(vo)) {
                try {
                    list.add(this.matchingUrl(vo));
                } catch (Exception ignored) {
                    // 如果oss异常无法连接则将数据直接返回
                    list.add(vo);
                }
            }
        }
        return list;
    }

    /**
     * 根据一组 ossIds 获取对应文件的 URL 列表
     *
     * @param ossIds 以逗号分隔的 ossId 字符串
     * @return 以逗号分隔的文件 URL 字符串
     */
    @Override
    public String selectUrlByIds(String ossIds) {
        List<String> list = new ArrayList<>();
        SysOssServiceImpl ossService = SpringUtils.getAopProxy(this);
        for (Long id : StringUtils.splitTo(ossIds, Convert::toLong)) {
            SysOssVo vo = ossService.getById(id);
            if (ObjectUtil.isNotNull(vo)) {
                try {
                    list.add(this.matchingUrl(vo).getUrl());
                } catch (Exception ignored) {
                    // 如果oss异常无法连接则将数据直接返回
                    list.add(vo.getUrl());
                }
            }
        }
        return StringUtils.joinComma(list);
    }

    @Override
    public List<OssDTO> selectByIds(String ossIds) {
        List<OssDTO> list = new ArrayList<>();
        for (Long id : StringUtils.splitTo(ossIds, Convert::toLong)) {
            SysOssVo vo = SpringUtils.getAopProxy(this).getById(id);
            if (ObjectUtil.isNotNull(vo)) {
                try {
                    vo.setUrl(this.matchingUrl(vo).getUrl());
                    list.add(BeanUtil.toBean(vo, OssDTO.class));
                } catch (Exception ignored) {
                    // 如果oss异常无法连接则将数据直接返回
                    list.add(BeanUtil.toBean(vo, OssDTO.class));
                }
            }
        }
        return list;
    }

    private LambdaQueryWrapper<SysOss> buildQueryWrapper(SysOssBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryWrapper<SysOss> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(bo.getFileName()), SysOss::getFileName, bo.getFileName());
        lqw.like(StringUtils.isNotBlank(bo.getOriginalName()), SysOss::getOriginalName, bo.getOriginalName());
        lqw.eq(StringUtils.isNotBlank(bo.getFileSuffix()), SysOss::getFileSuffix, bo.getFileSuffix());
        lqw.eq(StringUtils.isNotBlank(bo.getUrl()), SysOss::getUrl, bo.getUrl());
        lqw.between(params.get("beginCreateTime") != null && params.get("endCreateTime") != null,
            SysOss::getCreateTime, params.get("beginCreateTime"), params.get("endCreateTime"));
        lqw.eq(ObjectUtil.isNotNull(bo.getCreateBy()), SysOss::getCreateBy, bo.getCreateBy());
        lqw.eq(StringUtils.isNotBlank(bo.getService()), SysOss::getService, bo.getService());
        lqw.eq(StringUtils.isNotBlank(bo.getModule()), SysOss::getModule, bo.getModule());
        lqw.orderByAsc(SysOss::getOssId);
        return lqw;
    }

    /**
     * 根据 ossId 从缓存或数据库中获取 SysOssVo 对象
     *
     * @param ossId 文件在数据库中的唯一标识
     * @return SysOssVo 对象，包含文件信息
     */
    @Cacheable(cacheNames = CacheNames.SYS_OSS, key = "#ossId")
    @Override
    public SysOssVo getById(Long ossId) {
        return baseMapper.selectVoById(ossId);
    }


    /**
     * 文件下载方法，支持本地文件和OSS文件
     *
     * @param ossId    OSS对象ID
     * @param response HttpServletResponse对象，用于设置响应头和向客户端发送文件内容
     */
    @Override
    public void download(Long ossId, HttpServletResponse response) throws IOException {
        SysOssVo sysOss = SpringUtils.getAopProxy(this).getById(ossId);
        if (ObjectUtil.isNull(sysOss)) {
            throw new ServiceException("文件数据不存在!");
        }
        FileUtils.setAttachmentResponseHeader(response, sysOss.getOriginalName());
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE + "; charset=UTF-8");

        if ("local".equals(sysOss.getService())) {
            // 本地文件下载
            String fullPath = FileStorageUtils.getBasePath() + sysOss.getFileName();
            Path filePath = Paths.get(fullPath);
            if (!Files.exists(filePath)) {
                throw new ServiceException("文件不存在!");
            }
            response.setContentLengthLong(Files.size(filePath));
            Files.copy(filePath, response.getOutputStream());
        } else {
            // OSS文件下载
            OssClient storage = OssFactory.instance(sysOss.getService());
            storage.download(sysOss.getFileName(), response.getOutputStream(), response::setContentLengthLong);
        }
    }

    /**
     * 20260729-重构：上传 MultipartFile 到本地磁盘，并保存文件信息到数据库。
     * 改动：
     *   1. 入参增加 module，让上游（FlowEngineFileController）按需指定模块（以前强制写 common）。
     *   2. 替换调用链：当 module 已写出文件时，**不再二次调用 FlowEngineFileUploadUtils**。
     *      由调用方直接把已经写好的物理文件信息传给本方法，避免双写盘。
     *   3. 通过参数 externalUploadResult 把已写盘结果传进来（nullable）；为 null 则本方法自己写盘（保持向后兼容）。
     *
     * @param file   要上传的 MultipartFile 对象
     * @param module 业务模块（workflow / form / common 等）使用 FlowEngineFileUploadUtils.MODULE_*
     * @return 上传成功后的 SysOssVo 对象
     */
    @Override
    public SysOssVo upload(MultipartFile file, String module) {
        if (ObjectUtil.isNull(file) || file.isEmpty()) {
            throw new ServiceException("上传文件不能为空");
        }
        if (StringUtils.isBlank(module)) {
            module = FlowEngineFileUploadUtils.MODULE_COMMON;
        }
        String originalfileName = file.getOriginalFilename();

        // 使用统一工具类上传到指定模块
        FlowEngineFileUploadUtils.FileUploadResult uploadResult = FlowEngineFileUploadUtils.upload(file, module);

        // 构建上传结果
        UploadResult result = UploadResult.builder()
            .url(uploadResult.getUrl())
            .filename(uploadResult.getRelativePath())
            .size(uploadResult.getFileSize())
            .build();

        // 构建扩展信息
        SysOssExt ext1 = new SysOssExt();
        ext1.setFileSize(uploadResult.getFileSize());
        ext1.setContentType(uploadResult.getContentType());

        // 保存到数据库（module 字段为入参的 module，而不是固定 common）
        return buildResultEntity(
            originalfileName,
            uploadResult.getSuffix(),
            "local",
            module,
            uploadResult.getYearMonth(),
            result,
            ext1
        );
    }

    /**
     * 上传文件到本地磁盘，并保存文件信息到数据库
     * 使用 FlowEngineFileUploadUtils 统一工具类
     *
     * @param file 要上传的文件对象
     * @return 上传成功后的 SysOssVo 对象，包含文件信息
     */
    @Override
    public SysOssVo upload(File file) {
        if (ObjectUtil.isNull(file) || !file.isFile() || file.length() <= 0) {
            throw new ServiceException("上传文件不能为空");
        }

        // 使用统一工具类直接操作文件
        FlowEngineFileUploadUtils.FileUploadResult uploadResult = FlowEngineFileUploadUtils.upload(file, FlowEngineFileUploadUtils.MODULE_COMMON);

        // 构建上传结果
        UploadResult result = UploadResult.builder()
            .url(uploadResult.getUrl())
            .filename(uploadResult.getRelativePath())
            .size(file.length())
            .build();

        // 构建扩展信息
        SysOssExt ext1 = new SysOssExt();
        ext1.setFileSize(file.length());

        // 保存到数据库
        return buildResultEntity(
            file.getName(),
            uploadResult.getSuffix(),
            "local",
            FlowEngineFileUploadUtils.MODULE_COMMON,
            uploadResult.getYearMonth(),
            result,
            ext1
        );
    }

    /**
     * 构建保存到数据库的实体
     */
    private SysOssVo buildResultEntity(String originalfileName, String suffix, String configKey,
            String module, String yearMonth, UploadResult uploadResult, SysOssExt ext1) {
        SysOss oss = new SysOss();
        oss.setUrl(uploadResult.getUrl());
        oss.setFileSuffix(suffix);
        oss.setFileName(uploadResult.getFilename());
        oss.setOriginalName(originalfileName);
        oss.setService(configKey);
        oss.setModule(module);
        oss.setYearMonth(yearMonth);
        if (uploadResult.getSize() != null) {
            oss.setFileSize(uploadResult.getSize());
        }
        oss.setExt1(JsonUtils.toJsonString(ext1));
        baseMapper.insert(oss);
        SysOssVo sysOssVo = MapstructUtils.convert(oss, SysOssVo.class);
        return this.matchingUrl(sysOssVo);
    }

    /**
     * 删除OSS对象存储或本地文件
     *
     * @param ids     OSS对象ID串
     * @param isValid 判断是否需要校验
     * @return 结果
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            // 做一些业务上的校验,判断是否需要校验
        }
        List<SysOss> list = baseMapper.selectByIds(ids);
        for (SysOss sysOss : list) {
            if ("local".equals(sysOss.getService())) {
                // 本地存储：删除本地文件
                deleteLocalFile(sysOss.getFileName());
            } else {
                // OSS存储：删除OSS文件
                OssClient storage = OssFactory.instance(sysOss.getService());
                storage.delete(sysOss.getUrl());
            }
            // 【2026-08-09 修复】删除 OSS 后清理 SYS_OSS 缓存，避免 getById 返回已删除数据
            CacheUtils.evict(CacheNames.SYS_OSS, sysOss.getOssId());
        }
        return baseMapper.deleteByIds(ids) > 0;
    }

    /**
     * 删除本地文件
     *
     * @param fileName 文件相对路径，如: common/2026-07/xxx.png
     */
    private void deleteLocalFile(String fileName) {
        if (StringUtils.isBlank(fileName)) {
            return;
        }
        String fullPath = FileStorageUtils.getBasePath() + fileName;
        try {
            Path path = Paths.get(fullPath);
            Files.deleteIfExists(path);
        } catch (IOException e) {
            // 忽略删除失败
        }
    }

    /**
     * 桶类型为 private 的URL 修改为临时URL时长为120s
     * 本地存储（service=local）直接返回原URL，无需签名
     *
     * @param oss OSS对象
     * @return oss 匹配Url的OSS对象
     */
    private SysOssVo matchingUrl(SysOssVo oss) {
        // 本地存储直接返回，无需签名
        if ("local".equals(oss.getService())) {
            return oss;
        }
        OssClient storage = OssFactory.instance(oss.getService());
        // 仅修改桶类型为 private 的URL，临时URL时长为120s
        if (AccessPolicyType.PRIVATE == storage.getAccessPolicy()) {
            oss.setUrl(storage.createPresignedGetUrl(oss.getFileName(), Duration.ofSeconds(120)));
        }
        return oss;
    }
}
